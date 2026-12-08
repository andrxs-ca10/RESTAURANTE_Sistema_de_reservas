package com.lamesa.service;

import com.lamesa.repository.SincronizacionMesasRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(OutputCaptureExtension.class)
class SincronizacionMesasServiceTest {
    SincronizacionMesasRepository mesas;
    PlatformTransactionManager manager;
    RelojControlable reloj;
    SincronizacionMesasService servicio;

    @BeforeEach void preparar() {
        mesas = mock(SincronizacionMesasRepository.class);
        manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenAnswer(call -> new SimpleTransactionStatus());
        reloj = new RelojControlable(Instant.parse("2030-01-15T04:59:00Z"));
        servicio = new SincronizacionMesasService(mesas, reloj, manager);
    }

    @Test void noProgramaEscriturasAntesDelRunnerDeArranque() {
        servicio.sincronizarCambioDeDia();
        servicio.recuperarPendientes();
        servicio.sincronizar();
        verifyNoInteractions(mesas, manager);
    }

    @Test void arranqueEjecutaEnTransaccionPropiaYNoRepiteElMismoDia() {
        servicio.run(null);
        servicio.sincronizar();
        servicio.recuperarPendientes();
        servicio.sincronizarCambioDeDia();
        var orden = inOrder(manager, mesas);
        orden.verify(manager).getTransaction(argThat(def ->
            def.getPropagationBehavior() == TransactionDefinition.PROPAGATION_REQUIRES_NEW
                && def.getTimeout() == 5));
        orden.verify(mesas).sincronizar();
        orden.verify(manager).commit(any());
        verify(mesas, times(1)).sincronizar();
    }

    @Test void cambioDeDiaUsaBogotaAunqueElClockOriginalSeaUtc() {
        servicio.run(null); // UTC 15; Bogotá todavía 14.
        reloj.fijar("2030-01-15T05:00:00Z");
        servicio.sincronizarCambioDeDia();
        servicio.recuperarPendientes();
        verify(mesas, times(2)).sincronizar();
    }

    @Test void medianocheUtcNoEsCambioDeDiaEnBogota() {
        reloj.fijar("2030-01-15T23:59:00Z");
        servicio.run(null);
        reloj.fijar("2030-01-16T00:00:00Z");
        servicio.recuperarPendientes();
        verify(mesas, times(1)).sincronizar();
    }

    @Test void falloTemporalNoMarcaExitoYSeRecuperaSinReiniciar(CapturedOutput output) {
        doThrow(new DataAccessResourceFailureException("detalle sensible simulado"))
            .doNothing().when(mesas).sincronizar();
        servicio.run(null);
        assertThat(output.getAll()).contains("pendiente").doesNotContain("completada", "detalle sensible simulado");
        servicio.recuperarPendientes();
        servicio.recuperarPendientes();
        verify(mesas, times(2)).sincronizar();
        verify(manager, times(1)).rollback(any());
        verify(manager, times(1)).commit(any());
        assertThat(output.getAll()).contains("completada").doesNotContain("detalle sensible simulado");
    }

    @Test void noDeclaraExitoSiFallaElCommit() {
        doThrow(new TransactionSystemException("fallo simulado de commit"))
            .doNothing().when(manager).commit(any());
        servicio.run(null);
        servicio.recuperarPendientes();
        servicio.recuperarPendientes();
        verify(mesas, times(2)).sincronizar();
        verify(manager, times(2)).commit(any());
    }

    @Test void recuperaTambienSiNoSePudoAbrirLaTransaccion() {
        when(manager.getTransaction(any()))
            .thenThrow(new CannotCreateTransactionException("conexion simulada"))
            .thenReturn(new SimpleTransactionStatus());
        servicio.run(null);
        verifyNoInteractions(mesas);
        servicio.recuperarPendientes();
        verify(mesas).sincronizar();
    }

    @Test void recuperacionRecalculaLaFechaActualTrasVariosDiasDeFallo() {
        doThrow(new DataAccessResourceFailureException("simulacion"))
            .doThrow(new DataAccessResourceFailureException("simulacion"))
            .doNothing().when(mesas).sincronizar();
        servicio.run(null);
        reloj.fijar("2030-01-18T15:00:00Z");
        servicio.recuperarPendientes();
        servicio.recuperarPendientes();
        servicio.recuperarPendientes();
        verify(mesas, times(3)).sincronizar();
    }

    @Test void unaLlamadaQueCruzaMedianocheDejaPendienteElNuevoDia() {
        doAnswer(call -> { reloj.fijar("2030-01-15T05:00:00Z"); return null; })
            .doNothing().when(mesas).sincronizar();
        servicio.run(null);
        servicio.recuperarPendientes();
        verify(mesas, times(2)).sincronizar();
    }

    @Test void noSuperponeArranqueCambioDeDiaYRecuperacion() throws Exception {
        var dentro = new CountDownLatch(1);
        var liberar = new CountDownLatch(1);
        doAnswer(call -> {
            dentro.countDown();
            assertThat(liberar.await(5, TimeUnit.SECONDS)).isTrue();
            return null;
        }).when(mesas).sincronizar();
        try (var ejecutor = Executors.newSingleThreadExecutor()) {
            var primera = ejecutor.submit(() -> servicio.run(null));
            try {
                assertThat(dentro.await(5, TimeUnit.SECONDS)).isTrue();
                servicio.recuperarPendientes();
                servicio.sincronizarCambioDeDia();
                verify(mesas, times(1)).sincronizar();
            } finally {
                liberar.countDown();
            }
            primera.get(5, TimeUnit.SECONDS);
        }
        servicio.recuperarPendientes();
        verify(mesas, times(1)).sincronizar();
    }

    @Test void liberaExclusionAnteDefectoInesperadoSinOcultarlo() {
        doThrow(new IllegalStateException("defecto simulado"))
            .doNothing().when(mesas).sincronizar();
        assertThatThrownBy(() -> servicio.run(null)).isInstanceOf(IllegalStateException.class);
        servicio.recuperarPendientes();
        verify(mesas, times(2)).sincronizar();
    }

    private static final class RelojControlable extends Clock {
        private final AtomicReference<Instant> instante;
        private final ZoneId zona;
        RelojControlable(Instant instante) { this(new AtomicReference<>(instante), ZoneId.of("UTC")); }
        private RelojControlable(AtomicReference<Instant> instante, ZoneId zona) {
            this.instante = instante; this.zona = zona;
        }
        void fijar(String instante) { this.instante.set(Instant.parse(instante)); }
        @Override public ZoneId getZone() { return zona; }
        @Override public Clock withZone(ZoneId zona) { return new RelojControlable(instante, zona); }
        @Override public Instant instant() { return instante.get(); }
    }
}

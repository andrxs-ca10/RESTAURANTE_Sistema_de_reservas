package com.lamesa.service;

import com.lamesa.repository.SincronizacionMesasRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

/** Recalcula el resumen del día; no sustituye la disponibilidad por intervalo. */
@Service
@Profile("mysql")
@Order(10)
public class SincronizacionMesasService implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(SincronizacionMesasService.class);
    private final SincronizacionMesasRepository mesas;
    private final Clock reloj;
    private final TransactionTemplate transacciones;
    private final AtomicBoolean enCurso = new AtomicBoolean();
    private volatile boolean iniciado;
    private LocalDate fechaSincronizada;

    public SincronizacionMesasService(SincronizacionMesasRepository mesas, Clock reloj,
                                     PlatformTransactionManager manager) {
        this.mesas = mesas;
        this.reloj = reloj.withZone(ZoneId.of("America/Bogota"));
        this.transacciones = new TransactionTemplate(manager);
        this.transacciones.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.transacciones.setTimeout(5);
    }

    /** Order(10): después de ComprobacionBaseDatos(0), sin alterar su política de arranque. */
    @Override
    public void run(ApplicationArguments args) {
        iniciado = true;
        sincronizar();
    }

    @Scheduled(cron = "0 0 0 * * *", zone = "America/Bogota")
    public void sincronizarCambioDeDia() {
        sincronizar();
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void recuperarPendientes() {
        sincronizar();
    }

    public void sincronizar() {
        // El planificador puede activarse antes de los ApplicationRunner.
        if (!iniciado || !enCurso.compareAndSet(false, true)) return;
        try {
            LocalDate fecha = LocalDate.now(reloj);
            if (fecha.equals(fechaSincronizada)) return;
            try {
                transacciones.executeWithoutResult(status -> mesas.sincronizar());
                // Registrar solo después del commit; un fallo conserva la tarea pendiente.
                // Si la llamada cruza medianoche, la siguiente revisión recalcula el nuevo día.
                fechaSincronizada = fecha;
                LOG.info("Sincronización diaria de estados de mesas completada.");
            } catch (DataAccessException | TransactionException exception) {
                // No adjuntar excepción, causa, SQL, URL, usuario ni credenciales al log.
                LOG.warn("Sincronización de estados de mesas pendiente; se reintentará de forma controlada.");
            }
        } finally {
            enCurso.set(false);
        }
    }
}

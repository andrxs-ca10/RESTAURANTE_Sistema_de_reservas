package com.lamesa.config;

import com.lamesa.repository.SincronizacionMesasRepository;
import com.lamesa.service.SincronizacionMesasService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SincronizacionMesasConfigTest {
    @Test void registraAmbasTareasSoloConMysqlYElHorarioAcordado() throws Exception {
        try (var contexto = new AnnotationConfigApplicationContext()) {
            contexto.getEnvironment().setActiveProfiles("mysql");
            contexto.registerBean(SincronizacionMesasRepository.class, () -> mock(SincronizacionMesasRepository.class));
            contexto.registerBean(Clock.class, () -> Clock.fixed(Instant.parse("2030-01-15T15:00:00Z"), ZoneOffset.UTC));
            contexto.registerBean(PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class));
            contexto.register(SincronizacionMesasConfig.class, SincronizacionMesasService.class);
            contexto.refresh();
            var programacion = contexto.getBean(ScheduledAnnotationBeanPostProcessor.class);
            assertThat(programacion.getScheduledTasks()).hasSize(2);
            var diario = SincronizacionMesasService.class.getMethod("sincronizarCambioDeDia").getAnnotation(Scheduled.class);
            assertThat(diario.cron()).isEqualTo("0 0 0 * * *");
            assertThat(diario.zone()).isEqualTo("America/Bogota");
            var recuperar = SincronizacionMesasService.class.getMethod("recuperarPendientes").getAnnotation(Scheduled.class);
            assertThat(recuperar.fixedDelay()).isEqualTo(60_000);
            assertThat(recuperar.initialDelay()).isEqualTo(60_000);
        }
    }

    @Test void diagnosticoSinBdNoRegistraServicioNiProgramacion() {
        try (var contexto = new AnnotationConfigApplicationContext()) {
            contexto.getEnvironment().setActiveProfiles("sin-bd");
            contexto.register(SincronizacionMesasConfig.class, SincronizacionMesasService.class);
            contexto.refresh();
            assertThat(contexto.getBeansOfType(SincronizacionMesasService.class)).isEmpty();
            assertThat(contexto.getBeansOfType(ScheduledAnnotationBeanPostProcessor.class)).isEmpty();
        }
    }
}

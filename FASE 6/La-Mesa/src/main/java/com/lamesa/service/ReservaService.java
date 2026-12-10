package com.lamesa.service;

import com.lamesa.dto.CrearReservaForm;
import com.lamesa.dto.ReservaResumen;
import com.lamesa.repository.ReservaRepository;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("mysql")
@PreAuthorize("hasRole('CLIENTE') and hasAuthority('GESTIONAR_RESERVAS_PROPIAS')")
public class ReservaService {
    private final ReservaRepository reservas;
    private final Validator validator;
    private final Clock reloj;
    private final TraductorErroresReserva errores;
    private final NotificacionReservaService notificaciones;

    public ReservaService(ReservaRepository reservas, Validator validator, Clock reloj, TraductorErroresReserva errores,
                          NotificacionReservaService notificaciones) {
        this.reservas = reservas;
        this.validator = validator;
        this.reloj = reloj.withZone(ZoneId.of("America/Bogota"));
        this.errores = errores;
        this.notificaciones = notificaciones;
    }

    @Transactional
    public ReservaResumen crear(CrearReservaForm form) {
        if (form == null || !validator.validate(form).isEmpty()) {
            throw new IllegalArgumentException("Revisa la fecha, el intervalo, la mesa y la cantidad de personas.");
        }
        if (form.getFecha().isBefore(LocalDate.now(reloj))) {
            throw new IllegalArgumentException("Selecciona hoy o una fecha futura.");
        }

        // La disponibilidad previa es orientativa; el trigger SQL vuelve a bloquear y validar la mesa al insertar.
        form.aIntervalo();
        long idCliente = AuthService.identidad();
        try {
            long idReserva = reservas.insertar(idCliente, form);
            // B12: misma transacción; la entrega se programa para después del commit.
            notificaciones.registrarCreacion(idReserva);
            return reservas.buscarPropia(idReserva, idCliente)
                .orElseThrow(() -> new IllegalStateException("La reserva creada no pudo leerse dentro de su transacción."));
        } catch (DataAccessException error) {
            // Propagar la excepción no comprobada permite al interceptor transaccional revertir toda la operación.
            throw errores.traducir(error);
        }
    }
}

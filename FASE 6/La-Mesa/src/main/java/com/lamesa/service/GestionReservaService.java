package com.lamesa.service;

import com.lamesa.dto.ModificarReservaForm;
import com.lamesa.dto.ReservaResumen;
import com.lamesa.exception.RecursoNoEncontradoException;
import com.lamesa.exception.ReservaReglaException;
import com.lamesa.exception.ReservaReglaException.Tipo;
import com.lamesa.model.EstadoReserva;
import com.lamesa.repository.GestionReservaRepository;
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

/**
 * Modificación y cancelación de reservas propias (B11, HU-07). No es un segundo ReservaService: no crea
 * reservas ni replica reglas; MySQL revalida al actualizar y los errores se traducen con TraductorErroresReserva.
 */
@Service
@Profile("mysql")
@PreAuthorize("hasRole('CLIENTE') and hasAuthority('GESTIONAR_RESERVAS_PROPIAS')")
public class GestionReservaService {
    private final GestionReservaRepository gestion;
    private final ReservaRepository reservas;
    private final TraductorErroresReserva errores;
    private final Validator validator;
    private final Clock reloj;

    public GestionReservaService(GestionReservaRepository gestion, ReservaRepository reservas, TraductorErroresReserva errores,
                                 Validator validator, Clock reloj) {
        this.gestion = gestion;
        this.reservas = reservas;
        this.errores = errores;
        this.validator = validator;
        this.reloj = reloj.withZone(ZoneId.of("America/Bogota"));
    }

    /** Lectura para el formulario 10: solo reservas propias y activas. */
    @Transactional(readOnly = true)
    public ReservaResumen editablePropia(long idReserva) {
        var reserva = reservas.buscarPropia(validarId(idReserva), AuthService.identidad())
            .orElseThrow(RecursoNoEncontradoException::new);
        if (!activa(reserva.estado())) throw new ReservaReglaException(Tipo.REGLA_NEGOCIO);
        return reserva;
    }

    @Transactional
    public ReservaResumen modificarPropia(long idReserva, ModificarReservaForm form) {
        if (form == null || !validator.validate(form).isEmpty()) {
            throw new IllegalArgumentException("Revisa la fecha, el intervalo, la mesa y la cantidad de personas.");
        }
        if (form.getFecha().isBefore(LocalDate.now(reloj))) {
            throw new IllegalArgumentException("Selecciona hoy o una fecha futura.");
        }
        long idCliente = AuthService.identidad();
        bloquearActiva(validarId(idReserva), idCliente);
        try {
            if (gestion.modificar(idReserva, idCliente, form) != 1) throw new ReservaReglaException(Tipo.REGLA_NEGOCIO);
            return releer(idReserva, idCliente);
        } catch (DataAccessException error) {
            throw errores.traducir(error);
        }
    }

    @Transactional
    public ReservaResumen cancelarPropia(long idReserva) {
        long idCliente = AuthService.identidad();
        bloquearActiva(validarId(idReserva), idCliente);
        try {
            if (gestion.cancelar(idReserva, idCliente) != 1) throw new ReservaReglaException(Tipo.REGLA_NEGOCIO);
            return releer(idReserva, idCliente);
        } catch (DataAccessException error) {
            throw errores.traducir(error);
        }
    }

    /** Propiedad y estado comprobados dentro de la transacción, con la fila bloqueada (SELECT ... FOR UPDATE). */
    private void bloquearActiva(long idReserva, long idCliente) {
        EstadoReserva estado;
        try {
            estado = gestion.bloquearPropia(idReserva, idCliente).orElseThrow(RecursoNoEncontradoException::new);
        } catch (DataAccessException error) {
            throw errores.traducir(error);
        }
        if (!activa(estado)) throw new ReservaReglaException(Tipo.REGLA_NEGOCIO);
    }

    private ReservaResumen releer(long idReserva, long idCliente) {
        return reservas.buscarPropia(idReserva, idCliente)
            .orElseThrow(() -> new IllegalStateException("La reserva no pudo leerse dentro de su transacción."));
    }

    private static boolean activa(EstadoReserva estado) {
        return estado == EstadoReserva.PENDIENTE || estado == EstadoReserva.CONFIRMADA;
    }

    private static long validarId(long idReserva) {
        if (idReserva <= 0 || idReserva > Integer.MAX_VALUE) throw new IllegalArgumentException("Identificador de reserva inválido.");
        return idReserva;
    }
}

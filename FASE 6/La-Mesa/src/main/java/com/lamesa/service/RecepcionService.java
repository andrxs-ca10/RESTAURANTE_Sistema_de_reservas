package com.lamesa.service;

import com.lamesa.dto.FiltroRecepcionForm;
import com.lamesa.dto.ReubicarReservaForm;
import com.lamesa.dto.ReservaRecepcionItem;
import com.lamesa.dto.ReservaResumen;
import com.lamesa.model.EstadoReserva;
import com.lamesa.repository.RecepcionRepository;
import jakarta.validation.Validator;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("mysql")
@PreAuthorize("hasAnyRole('RECEPCIONISTA','ADMINISTRADOR') and hasAuthority('VER_PANEL_RESERVAS')")
public class RecepcionService {
    private final RecepcionRepository reservas;
    private final Validator validator;

    public RecepcionService(RecepcionRepository reservas, Validator validator) {
        this.reservas = reservas;
        this.validator = validator;
    }

    @Transactional(readOnly = true)
    public List<ReservaRecepcionItem> listar(FiltroRecepcionForm filtro) {
        if (filtro == null || !validator.validate(filtro).isEmpty()) {
            throw new IllegalArgumentException("Revisa la fecha y el estado del filtro.");
        }
        return List.copyOf(reservas.listar(filtro));
    }

    @Transactional(readOnly = true)
    public Map<EstadoReserva, Long> contarEstados(LocalDate fecha) {
        if (fecha == null || fecha.getYear() < 1000 || fecha.getYear() > 9999) {
            throw new IllegalArgumentException("La fecha del panel no es válida.");
        }
        return Map.copyOf(reservas.contarEstados(fecha));
    }

    @Transactional(readOnly = true)
    public java.util.Optional<ReservaRecepcionItem> detalle(long idReserva) {
        validarIdReserva(idReserva);
        return reservas.buscar(idReserva);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('RECEPCIONISTA','ADMINISTRADOR') and hasAuthority('VER_PANEL_RESERVAS') and hasAuthority('GESTIONAR_RESERVAS_TODAS')")
    public ReservaResumen confirmar(long idReserva) {
        validarIdReserva(idReserva);
        EstadoReserva estado = reservas.bloquearEstado(idReserva)
            .orElseThrow(() -> new IllegalArgumentException("La reserva ya no existe."));
        if (estado == EstadoReserva.CONFIRMADA) {
            return resumen(reservas.buscar(idReserva).orElseThrow());
        }
        if (estado != EstadoReserva.PENDIENTE) {
            throw new IllegalArgumentException("Solo puedes confirmar una reserva pendiente.");
        }
        if (!reservas.confirmarPendiente(idReserva)) {
            throw new IllegalArgumentException("La reserva cambió; actualiza el panel antes de continuar.");
        }
        return resumen(reservas.buscar(idReserva).orElseThrow(
            () -> new IllegalStateException("No se pudo leer la reserva después de confirmarla.")));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('RECEPCIONISTA','ADMINISTRADOR') and hasAuthority('VER_PANEL_RESERVAS') and hasAuthority('GESTIONAR_RESERVAS_TODAS')")
    public ReservaResumen reubicar(long idReserva, ReubicarReservaForm form) {
        validarIdReserva(idReserva);
        if (form == null || !validator.validate(form).isEmpty()) {
            throw new IllegalArgumentException("Selecciona una mesa válida.");
        }
        EstadoReserva estado = reservas.bloquearEstado(idReserva)
            .orElseThrow(() -> new IllegalArgumentException("La reserva ya no existe."));
        if (estado != EstadoReserva.PENDIENTE && estado != EstadoReserva.CONFIRMADA) {
            throw new IllegalArgumentException("Una reserva cancelada o finalizada no se puede reubicar.");
        }
        ReservaRecepcionItem actual = reservas.buscar(idReserva).orElseThrow(
            () -> new IllegalStateException("No se pudo leer la reserva para reubicarla."));
        if (actual.idMesa() == form.getIdMesa()) {
            return resumen(actual);
        }
        if (!reservas.cambiarMesa(idReserva, form.getIdMesa())) {
            throw new IllegalArgumentException("La reserva cambió; actualiza el detalle antes de continuar.");
        }
        return resumen(reservas.buscar(idReserva).orElseThrow(
            () -> new IllegalStateException("No se pudo leer la reserva después de reubicarla.")));
    }

    private void validarIdReserva(long idReserva) {
        if (idReserva <= 0 || idReserva > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("El identificador de reserva no es válido.");
        }
    }

    private ReservaResumen resumen(ReservaRecepcionItem fila) {
        return new ReservaResumen(fila.idReserva(), fila.codigoUnico(), fila.idMesa(), fila.numeroMesa(),
            fila.fecha(), fila.horaInicio(), fila.horaFin(), fila.personas(), fila.estado(), fila.fechaCreacion());
    }
}

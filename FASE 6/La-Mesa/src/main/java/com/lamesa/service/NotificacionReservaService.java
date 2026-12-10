package com.lamesa.service;

import com.lamesa.dto.NotificacionVista;
import com.lamesa.repository.NotificacionRepository;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Notificación de creación de reserva (B12, RF-06). Se registra dentro de la transacción de ReservaService y
 * solo se entrega después del commit: un rollback no deja fila ni envío.
 */
@Service
@Profile("mysql")
public class NotificacionReservaService {
    public static final String TIPO_CREACION = "CREACION";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private final NotificacionRepository notificaciones;
    private final EntregaNotificacionService entrega;

    public NotificacionReservaService(NotificacionRepository notificaciones, EntregaNotificacionService entrega) {
        this.notificaciones = notificaciones;
        this.entrega = entrega;
    }

    /** Solo para componentes confiables (ReservaService); exige la transacción activa de la creación. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrarCreacion(long idReservaInterno) {
        if (idReservaInterno <= 0 || idReservaInterno > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Identificador de reserva inválido.");
        }
        // Evento repetido: la fila ya existe y no se programa otra entrega.
        if (notificaciones.buscarPorReserva(idReservaInterno).isPresent()) return;
        var reserva = notificaciones.datosReserva(idReservaInterno)
            .orElseThrow(() -> new IllegalStateException("La reserva a notificar no existe en la transacción."));
        String mensaje = "Tu reserva " + reserva.codigo() + " para el " + FECHA.format(reserva.fecha()) + " de "
            + HORA.format(reserva.horaInicio()) + " a " + HORA.format(reserva.horaFin())
            + " fue registrada. Presenta este código al llegar al restaurante.";
        long idNotificacion;
        try {
            idNotificacion = notificaciones.insertar(idReservaInterno, TIPO_CREACION, mensaje);
        } catch (DuplicateKeyException repetida) {
            // UNIQUE(id_reserva): otra llamada concurrente ya la registró; no se duplica ni se reenvía.
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                entrega.encolar(idNotificacion);
            }
        });
    }

    @PreAuthorize("hasRole('CLIENTE') and hasAuthority('GESTIONAR_RESERVAS_PROPIAS')")
    @Transactional(readOnly = true)
    public List<NotificacionVista> listarPropias() {
        return List.copyOf(notificaciones.listarPropias(AuthService.identidad()));
    }
}

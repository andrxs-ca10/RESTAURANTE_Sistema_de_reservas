package com.lamesa.service;

import com.lamesa.dto.HistorialReservaItem;
import com.lamesa.repository.ConsultaReservaRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consulta de reservas propias del cliente autenticado (HU-11). La identidad procede siempre de la sesión.
 * detallePropio devuelve HistorialReservaItem mientras ReservaResumen (B03) no esté integrado en dev.
 */
@Service
@Profile("mysql")
@PreAuthorize("hasRole('CLIENTE') and hasAuthority('GESTIONAR_RESERVAS_PROPIAS')")
@Transactional(readOnly = true)
public class ConsultaReservaService {
    private final ConsultaReservaRepository reservas;
    private final Clock reloj;

    public ConsultaReservaService(ConsultaReservaRepository reservas, Clock reloj) {
        this.reservas = reservas;
        this.reloj = reloj.withZone(ZoneId.of("America/Bogota"));
    }

    public List<HistorialReservaItem> historialPropio() {
        return List.copyOf(reservas.historial(AuthService.identidad()));
    }

    public Optional<HistorialReservaItem> detallePropio(long idReserva) {
        if (idReserva <= 0 || idReserva > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Identificador de reserva inválido.");
        }
        return reservas.detalle(AuthService.identidad(), idReserva);
    }

    public Optional<HistorialReservaItem> proximaPropia() {
        var ahora = LocalDateTime.now(reloj);
        return reservas.proxima(AuthService.identidad(), ahora.toLocalDate(), ahora.toLocalTime());
    }
}

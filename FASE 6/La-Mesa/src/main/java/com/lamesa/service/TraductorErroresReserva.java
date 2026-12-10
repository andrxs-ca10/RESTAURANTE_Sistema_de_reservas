package com.lamesa.service;

import com.lamesa.exception.ReservaInfraestructuraException;
import com.lamesa.exception.ReservaReglaException;
import com.lamesa.exception.ReservaReglaException.Tipo;
import java.sql.SQLException;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;

/** Para operaciones de reserva: el servicio propietario debe lanzar el resultado y conservar rollback. */
@Component
@Profile("mysql")
public class TraductorErroresReserva {
    private static final Logger LOG = LoggerFactory.getLogger(TraductorErroresReserva.class);

    public RuntimeException traducir(DataAccessException error) {
        Objects.requireNonNull(error, "Falta el error de acceso a datos");
        if (error.getMostSpecificCause() instanceof SQLException sql) {
            if (sql.getErrorCode() == 1644 && "45000".equals(sql.getSQLState())) {
                return new ReservaReglaException(Tipo.REGLA_NEGOCIO);
            }
            // 1062 requiere contexto de operación/restricción. No culpar al usuario por una secuencia defectuosa.
            if (sql.getErrorCode() != 1062 && (sql.getErrorCode() == 1213 || sql.getErrorCode() == 1205
                    || "40001".equals(sql.getSQLState()))) {
                return new ReservaReglaException(Tipo.CONFLICTO_TEMPORAL);
            }
        } else if (error instanceof PessimisticLockingFailureException) {
            return new ReservaReglaException(Tipo.CONFLICTO_TEMPORAL);
        }
        // No copiar SQL, valores, identificadores, URL, usuario, mensaje del proveedor ni su causa.
        LOG.warn("Operación de reserva no completada por infraestructura o error SQL no clasificado.");
        return new ReservaInfraestructuraException();
    }
}

package com.lamesa.service;

import com.lamesa.dto.ConsultaDisponibilidadForm;
import com.lamesa.dto.MesaDisponible;
import com.lamesa.exception.ConsultaDisponibilidadException;
import com.lamesa.exception.ConsultaDisponibilidadException.Tipo;
import com.lamesa.repository.DisponibilidadRepository;
import jakarta.validation.Validator;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Profile("mysql")
@PreAuthorize("hasAnyRole('CLIENTE','RECEPCIONISTA','ADMINISTRADOR') and hasAuthority('CONSULTAR_DISPONIBILIDAD')")
public class DisponibilidadService {
    private static final Logger LOG = LoggerFactory.getLogger(DisponibilidadService.class);
    private final DisponibilidadRepository mesas;
    private final Clock reloj;
    private final Validator validator;
    private final TransactionTemplate consultas;

    public DisponibilidadService(DisponibilidadRepository mesas, Clock reloj, Validator validator,
                                 PlatformTransactionManager manager) {
        this.mesas = mesas;
        this.reloj = reloj.withZone(ZoneId.of("America/Bogota"));
        this.validator = validator;
        this.consultas = new TransactionTemplate(manager);
        this.consultas.setReadOnly(true);
        this.consultas.setTimeout(5);
    }

    public List<MesaDisponible> consultar(ConsultaDisponibilidadForm form) {
        if (form == null || !validator.validate(form).isEmpty()) {
            throw new ConsultaDisponibilidadException(Tipo.DATOS_INVALIDOS, null,
                "Revisa la fecha, el intervalo y la cantidad de personas.");
        }
        if (form.getFecha().isBefore(LocalDate.now(reloj))) {
            throw new ConsultaDisponibilidadException(Tipo.DATOS_INVALIDOS, "fecha",
                "Selecciona hoy o una fecha futura.");
        }
        // Horarios, anticipación, capacidad y cruces proceden de la configuración y el SQL existentes.
        try {
            return List.copyOf(consultas.execute(status -> mesas.consultar(form.aIntervalo())));
        } catch (DataAccessException exception) {
            if (exception.getMostSpecificCause() instanceof SQLException sql
                    && sql.getErrorCode() == 1644 && "45000".equals(sql.getSQLState())) {
                throw new ConsultaDisponibilidadException(Tipo.DATOS_INVALIDOS, null,
                    "Revisa el horario de atención y la anticipación mínima del restaurante.");
            }
            throw noDisponible();
        } catch (TransactionException exception) {
            throw noDisponible();
        }
    }

    private ConsultaDisponibilidadException noDisponible() {
        LOG.warn("No se pudo consultar la disponibilidad de mesas.");
        return new ConsultaDisponibilidadException(Tipo.NO_DISPONIBLE, null,
            "No pudimos consultar la disponibilidad. Inténtalo nuevamente más tarde.");
    }
}

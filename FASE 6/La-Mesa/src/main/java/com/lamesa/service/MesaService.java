package com.lamesa.service;

import com.lamesa.dto.CrearMesaForm;
import com.lamesa.dto.EditarMesaForm;
import com.lamesa.dto.MesaVista;
import com.lamesa.exception.DatoDuplicadoException;
import com.lamesa.repository.MesaRepository;
import jakarta.validation.Validator;
import java.sql.SQLException;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("mysql")
@PreAuthorize("hasAnyRole('RECEPCIONISTA','ADMINISTRADOR') and hasAuthority('GESTIONAR_MESAS')")
public class MesaService {
    private final MesaRepository mesas;
    private final Validator validator;

    public MesaService(MesaRepository mesas, Validator validator) {
        this.mesas = mesas;
        this.validator = validator;
    }

    @Transactional(readOnly = true)
    public List<MesaVista> listar() {
        return List.copyOf(mesas.listar());
    }

    @Transactional(readOnly = true)
    public MesaVista obtener(long idMesa) {
        return mesas.porId(idCompatible(idMesa))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public MesaVista crear(CrearMesaForm form) {
        validar(form);
        try {
            long idMesa = mesas.insertar(form.getNumero(), form.getCapacidad(), form.getUbicacion().strip());
            return mesas.porId(idCompatible(idMesa))
                .orElseThrow(() -> new IllegalStateException("No se encontró la mesa creada por su clave generada."));
        } catch (DuplicateKeyException exception) {
            throw new DatoDuplicadoException("numero");
        }
    }

    @Transactional
    public MesaVista editar(long idMesa, EditarMesaForm form) {
        validar(form);
        int id = idCompatible(idMesa);
        mesas.porIdParaEditar(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String estado = form.getEstado() == null || form.getEstado().isBlank()
            ? null : form.getEstado();
        try {
            int actualizadas = mesas.actualizar(id, form.getNumero(), form.getCapacidad(),
                form.getUbicacion().strip(), estado);
            if (actualizadas != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        } catch (DuplicateKeyException exception) {
            throw new DatoDuplicadoException("numero");
        } catch (DataAccessException exception) {
            if (esReglaCapacidad(exception)) {
                throw new MesaReglaException("capacidad",
                    "La capacidad no puede ser menor a la de una reserva activa vigente.");
            }
            throw exception;
        }
        return mesas.porId(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private int idCompatible(long idMesa) {
        if (idMesa <= 0 || idMesa > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("El identificador de mesa no es válido.");
        }
        return (int) idMesa;
    }

    private void validar(Object form) {
        if (form == null || !validator.validate(form).isEmpty()) {
            throw new IllegalArgumentException("Revisa los datos de la mesa.");
        }
    }

    private boolean esReglaCapacidad(DataAccessException exception) {
        Throwable causa = exception.getMostSpecificCause();
        return causa instanceof SQLException sql && sql.getErrorCode() == 1644
            && "45000".equals(sql.getSQLState());
    }

    /** Error de campo seguro originado por el trigger de capacidad existente. */
    public static final class MesaReglaException extends RuntimeException {
        private final String campo;

        public MesaReglaException(String campo, String mensaje) {
            super(mensaje);
            this.campo = campo;
        }

        public String campo() { return campo; }
    }
}

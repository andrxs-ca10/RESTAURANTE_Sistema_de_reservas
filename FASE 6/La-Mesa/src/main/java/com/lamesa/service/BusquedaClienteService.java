package com.lamesa.service;

import com.lamesa.dto.BusquedaClienteForm;
import com.lamesa.dto.ClienteResumen;
import com.lamesa.dto.CriterioCliente;
import com.lamesa.repository.BusquedaClienteRepository;
import jakarta.validation.Validator;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("mysql")
@PreAuthorize("hasAnyRole('RECEPCIONISTA','ADMINISTRADOR') and hasAuthority('BUSCAR_CLIENTES')")
public class BusquedaClienteService {
    private final BusquedaClienteRepository clientes;
    private final Validator validator;

    public BusquedaClienteService(BusquedaClienteRepository clientes, Validator validator) {
        this.clientes = clientes;
        this.validator = validator;
    }

    @Transactional(readOnly = true, timeout = 5)
    public List<ClienteResumen> buscar(BusquedaClienteForm form) {
        if (form == null || !validator.validate(form).isEmpty()) {
            throw new BusquedaInvalidaException("texto", "Escribe un criterio y un texto válido.");
        }
        String texto = form.getTexto().strip();
        int maximo = switch (form.getCriterio()) {
            case NOMBRE -> 100;
            case TELEFONO -> 20;
            case CORREO -> 120;
        };
        if (texto.length() > maximo) {
            throw new BusquedaInvalidaException("texto",
                "El texto supera el tamaño permitido para el criterio seleccionado.");
        }
        return List.copyOf(clientes.buscar(form.getCriterio(), texto));
    }

    @Transactional(readOnly = true, timeout = 5)
    public ClienteResumen detalle(long idCliente) {
        if (idCliente <= 0 || idCliente > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("El identificador de cliente no es válido.");
        }
        return clientes.porIdCliente(idCliente)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public static final class BusquedaInvalidaException extends RuntimeException {
        private final String campo;

        public BusquedaInvalidaException(String campo, String mensaje) {
            super(mensaje);
            this.campo = campo;
        }

        public String campo() { return campo; }
    }
}

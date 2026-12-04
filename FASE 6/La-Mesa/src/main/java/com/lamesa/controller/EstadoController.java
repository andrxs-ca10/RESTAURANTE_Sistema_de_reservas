package com.lamesa.controller;

import com.lamesa.service.ComprobacionBaseDatos;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** No expone versiones, credenciales, excepciones ni datos personales. */
@RestController
@RequestMapping("/estado")
public class EstadoController {
    private final ObjectProvider<ComprobacionBaseDatos> comprobacion;

    public EstadoController(ObjectProvider<ComprobacionBaseDatos> comprobacion) {
        this.comprobacion = comprobacion;
    }

    @GetMapping("/vivo")
    public Map<String, String> vivo() {
        return Map.of("estado", "ACTIVO", "aplicacion", "La Mesa");
    }

    @GetMapping("/listo")
    public ResponseEntity<Map<String, String>> listo() {
        var verificador = comprobacion.getIfAvailable();
        if (verificador == null || !verificador.disponible()) {
            return ResponseEntity.status(503).body(Map.of("estado", "NO_DISPONIBLE"));
        }
        return ResponseEntity.ok(Map.of("estado", "LISTO"));
    }
}

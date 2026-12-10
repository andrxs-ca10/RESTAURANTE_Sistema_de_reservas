package com.lamesa.controller;

import com.lamesa.service.ComprobanteService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Comprobante 08B y su QR (B13). Ambas rutas comprueban titular y permiso en el servicio. */
@Controller
@Profile("mysql")
public class ComprobanteController {
    private final ComprobanteService comprobantes;

    public ComprobanteController(ComprobanteService comprobantes) {
        this.comprobantes = comprobantes;
    }

    @GetMapping("/cliente/reservas/{id}/comprobante")
    public String comprobante(@PathVariable long id, Model modelo) {
        modelo.addAttribute("comprobante", comprobantes.obtenerPropio(id));
        return "cliente/comprobante";
    }

    // Sin "produces": los errores 404/400 deben poder renderizar su página HTML habitual.
    @GetMapping("/cliente/reservas/{id}/qr")
    public ResponseEntity<byte[]> qr(@PathVariable long id) {
        return ResponseEntity.ok()
            .contentType(MediaType.IMAGE_PNG)
            .cacheControl(CacheControl.noStore().cachePrivate())
            .body(comprobantes.generarQrPropio(id));
    }
}

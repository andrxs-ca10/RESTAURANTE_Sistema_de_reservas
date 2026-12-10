package com.lamesa.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/** Datos permitidos para revisar y confirmar un cambio de cuenta. */
public class ConfirmarCuentaForm {
    @NotNull(message = "Selecciona un rol válido.")
    @Positive(message = "Selecciona un rol válido.")
    @Max(value = Integer.MAX_VALUE, message = "Selecciona un rol válido.")
    private Long rol;

    @NotNull(message = "Selecciona un estado válido.")
    @Pattern(regexp = "ACTIVO|INACTIVO", message = "Selecciona un estado válido.")
    private String estado;

    public Long getRol() { return rol; }
    public void setRol(Long rol) { this.rol = rol; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
}

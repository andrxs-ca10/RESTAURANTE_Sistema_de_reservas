package com.lamesa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** No contiene el ID, que se recibe únicamente por la ruta. */
public class EditarMesaForm {
    @Positive(message = "El número de mesa debe ser mayor que cero.")
    private int numero;

    @Positive(message = "La capacidad debe ser mayor que cero.")
    private int capacidad;

    @NotBlank(message = "Escribe la ubicación de la mesa.")
    @Size(max = 50, message = "La ubicación admite máximo 50 caracteres.")
    private String ubicacion = "";

    @Pattern(regexp = "^(|LIBRE|OCUPADA|INACTIVA|MANTENIMIENTO)$",
        message = "Selecciona un estado manual válido.")
    private String estado;

    public int getNumero() { return numero; }
    public void setNumero(int numero) { this.numero = numero; }
    public int getCapacidad() { return capacidad; }
    public void setCapacidad(int capacidad) { this.capacidad = capacidad; }
    public String getUbicacion() { return ubicacion; }
    public void setUbicacion(String ubicacion) { this.ubicacion = ubicacion; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
}

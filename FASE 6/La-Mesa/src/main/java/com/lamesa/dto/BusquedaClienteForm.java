package com.lamesa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Búsqueda de un cliente por un único criterio. */
public class BusquedaClienteForm {
    @NotNull(message = "Selecciona un criterio de búsqueda.")
    private CriterioCliente criterio;

    @NotBlank(message = "Escribe el dato que deseas buscar.")
    @Size(max = 120, message = "El texto de búsqueda supera el tamaño permitido.")
    private String texto = "";

    public CriterioCliente getCriterio() { return criterio; }
    public void setCriterio(CriterioCliente criterio) { this.criterio = criterio; }
    public String getTexto() { return texto; }
    public void setTexto(String texto) { this.texto = texto; }
}

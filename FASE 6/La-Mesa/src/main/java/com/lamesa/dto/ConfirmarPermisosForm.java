package com.lamesa.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

/** Conjunto de permisos elegido para la revisión previa al cambio. */
public class ConfirmarPermisosForm {
    @Size(max = 256, message = "La selección de permisos no es válida.")
    private List<@NotNull(message = "Selecciona permisos válidos.")
            @Positive(message = "Selecciona permisos válidos.") Integer> seleccion = new ArrayList<>();

    @AssertTrue(message = "La selección contiene permisos repetidos.")
    public boolean isSeleccionSinDuplicados() {
        return seleccion == null || seleccion.stream().distinct().count() == seleccion.size();
    }

    public List<Integer> getSeleccion() { return seleccion; }
    public void setSeleccion(List<Integer> seleccion) { this.seleccion = seleccion; }
}

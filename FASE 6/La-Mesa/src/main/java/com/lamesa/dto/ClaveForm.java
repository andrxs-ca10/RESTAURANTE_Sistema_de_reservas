package com.lamesa.dto;

import jakarta.validation.constraints.*;
import com.lamesa.validation.PoliticaContrasena;

public class ClaveForm {
    @NotBlank(message="Escribe tu nueva contraseña") @Size(max=72) private String contrasena="";
    @NotBlank(message="Confirma la contraseña") @Size(max=72) private String confirmacion="";
    @AssertTrue(message="Cumple los cinco requisitos y el límite de 72 bytes UTF-8")
    public boolean isClaveValida(){return PoliticaContrasena.valida(contrasena);}
    @AssertTrue(message="Las contraseñas no coinciden") public boolean isCoinciden(){return contrasena!=null && contrasena.equals(confirmacion);}
    public String getContrasena(){return contrasena;} public void setContrasena(String s){contrasena=s;}
    public String getConfirmacion(){return confirmacion;} public void setConfirmacion(String s){confirmacion=s;}
}

package com.lamesa.dto;

import jakarta.validation.constraints.*;

public class PerfilForm {
    @NotBlank(message="Escribe tu nombre") @Size(max=100) @Pattern(regexp="[\\p{L}\\p{M}][\\p{L}\\p{M} .'-]{1,99}",message="Escribe un nombre válido") private String nombre;
    @NotBlank @Email(message="Ingresa un correo válido") @Size(max=120) private String correo;
    @NotBlank @Pattern(regexp="(?=.{7,20}$)(?=(?:\\D*\\d){7,20}\\D*$)\\+?[0-9() -]+",message="Usa hasta 20 caracteres y al menos 7 dígitos de teléfono") private String telefono;
    public String getNombre(){return nombre;} public void setNombre(String v){nombre=v;}
    public String getCorreo(){return correo;} public void setCorreo(String v){correo=v;}
    public String getTelefono(){return telefono;} public void setTelefono(String v){telefono=v;}
}

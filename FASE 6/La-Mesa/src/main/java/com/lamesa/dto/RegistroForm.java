package com.lamesa.dto;

import jakarta.validation.constraints.*;
import com.lamesa.validation.PoliticaContrasena;

public class RegistroForm {
    @NotBlank(message="Escribe tu nombre completo") @Size(max=100,message="Máximo 100 caracteres")
    @Pattern(regexp="[\\p{L}\\p{M}][\\p{L}\\p{M} .'-]{1,99}",message="Escribe un nombre válido")
    private String nombre="";
    @NotBlank(message="Escribe tu correo") @Email(message="Ingresa un correo válido") @Size(max=120,message="Máximo 120 caracteres")
    private String correo="";
    @NotBlank(message="Escribe tu teléfono") @Pattern(regexp="(?=.{7,20}$)(?=(?:\\D*\\d){7,20}\\D*$)\\+?[0-9() -]+",message="Usa hasta 20 caracteres y al menos 7 dígitos de teléfono")
    private String telefono="";
    @NotBlank(message="Escribe una contraseña") @Size(max=72,message="Máximo 72 bytes UTF-8")
    private String contrasena="";
    @NotBlank(message="Confirma tu contraseña") @Size(max=72,message="Máximo 72 bytes UTF-8")
    private String confirmacion="";
    @AssertTrue(message="La contraseña debe tener 8 caracteres, mayúscula, minúscula, número y símbolo; máximo 72 bytes UTF-8")
    public boolean isClaveValida() { return PoliticaContrasena.valida(contrasena); }
    @AssertTrue(message="Las contraseñas no coinciden") public boolean isCoinciden() { return contrasena!=null && contrasena.equals(confirmacion); }
    public String getNombre(){return nombre;} public void setNombre(String v){nombre=v;}
    public String getCorreo(){return correo;} public void setCorreo(String v){correo=v;}
    public String getTelefono(){return telefono;} public void setTelefono(String v){telefono=v;}
    public String getContrasena(){return contrasena;} public void setContrasena(String v){contrasena=v;}
    public String getConfirmacion(){return confirmacion;} public void setConfirmacion(String v){confirmacion=v;}
}

package com.lamesa.dto;

import java.util.Objects;

/**
 * Resultado técnico de un intento de entrega. No es un estado de la tabla: solo CONFIRMADO por SMTP se persiste
 * como ENVIADA; FALLIDO como FALLIDA; LOCAL e INDETERMINADO dejan la fila PENDIENTE y no se reenvían solos.
 */
public record ResultadoEnvio(Canal canal, Resultado resultado, String referencia) {
    public enum Canal { LOCAL, SMTP }
    public enum Resultado { CONFIRMADO, FALLIDO, INDETERMINADO, OMITIDO }

    public ResultadoEnvio {
        Objects.requireNonNull(canal, "Falta el canal");
        Objects.requireNonNull(resultado, "Falta el resultado");
    }
}

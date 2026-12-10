package com.lamesa.model;

/**
 * Valores del ENUM notificaciones.estado_envio del SQL académico.
 * ENVIADA = aceptación técnica confirmada por SMTP, no lectura del destinatario.
 * Una salida local o un resultado indeterminado permanecen PENDIENTE (sin migración aprobada).
 */
public enum EstadoEnvio {
    PENDIENTE,
    ENVIADA,
    FALLIDA
}

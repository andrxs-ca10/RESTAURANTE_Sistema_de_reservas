package com.lamesa.validation;

import java.nio.charset.StandardCharsets;

public final class PoliticaContrasena {
    private PoliticaContrasena() {}
    public static boolean valida(String valor) {
        return valor!=null && valor.codePointCount(0,valor.length())>=8
            && valor.getBytes(StandardCharsets.UTF_8).length<=72
            && valor.codePoints().anyMatch(Character::isUpperCase)
            && valor.codePoints().anyMatch(Character::isLowerCase)
            && valor.codePoints().anyMatch(Character::isDigit)
            && valor.codePoints().anyMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c));
    }
}

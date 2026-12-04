package com.lamesa;

import com.lamesa.validation.PoliticaContrasena;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class PoliticaContrasenaTest {
    @Test void exigeTodosLosRequisitos(){
        assertThat(PoliticaContrasena.valida("simple")).isFalse();
        assertThat(PoliticaContrasena.valida("abcdefgh1!")).isFalse();
        assertThat(PoliticaContrasena.valida("ABCDEFGH1!")).isFalse();
        assertThat(PoliticaContrasena.valida("Abcdefgh!a")).isFalse();
        assertThat(PoliticaContrasena.valida("Abcdefgh12")).isFalse();
        assertThat(PoliticaContrasena.valida("Abcdefg9!h")).isTrue();
    }
    @Test void limitaBytesUtf8SinTruncar(){
        assertThat(PoliticaContrasena.valida("Aa1!"+"x".repeat(68))).isTrue();
        assertThat(PoliticaContrasena.valida("Aa1!"+"x".repeat(69))).isFalse();
        assertThat(PoliticaContrasena.valida("Aa1!"+"ñ".repeat(35))).isFalse();
    }
}

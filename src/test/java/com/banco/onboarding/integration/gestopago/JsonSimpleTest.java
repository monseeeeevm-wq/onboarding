package com.banco.onboarding.integration.gestopago;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JsonSimpleTest {

    @Test
    void escribir_numerosYTextos_generaJsonEnOrden() {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("idServicio", 79);
        datos.put("referencia", "AB1");
        datos.put("montoPago", new BigDecimal("150.50"));

        assertThat(JsonSimple.escribir(datos)).isEqualTo("{\"idServicio\":79,\"referencia\":\"AB1\",\"montoPago\":150.50}");
    }

    @Test
    void escribir_textoConComillasYBarras_loEscapa() {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("texto", "a\"b\\c");

        assertThat(JsonSimple.escribir(datos)).isEqualTo("{\"texto\":\"a\\\"b\\\\c\"}");
    }

    @Test
    void escribir_decimalGrande_noUsaNotacionCientifica() {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("montoPago", new BigDecimal("1E+3"));

        assertThat(JsonSimple.escribir(datos)).isEqualTo("{\"montoPago\":1000}");
    }
}

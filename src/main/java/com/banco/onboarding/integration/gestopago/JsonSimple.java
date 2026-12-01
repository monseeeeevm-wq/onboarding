package com.banco.onboarding.integration.gestopago;

import java.math.BigDecimal;
import java.util.Map;

final class JsonSimple {

    private JsonSimple() {
    }

    static String escribir(Map<String, Object> datos) {
        StringBuilder json = new StringBuilder("{");
        boolean primero = true;
        for (Map.Entry<String, Object> entrada : datos.entrySet()) {
            if (!primero) {
                json.append(',');
            }
            primero = false;
            json.append('"').append(escapar(entrada.getKey())).append("\":").append(valor(entrada.getValue()));
        }
        return json.append('}').toString();
    }

    private static String valor(Object valor) {
        if (valor instanceof BigDecimal decimal) {
            return decimal.toPlainString();
        }
        if (valor instanceof Number numero) {
            return numero.toString();
        }
        return "\"" + escapar(String.valueOf(valor)) + "\"";
    }

    private static String escapar(String texto) {
        StringBuilder resultado = new StringBuilder();
        for (char c : texto.toCharArray()) {
            switch (c) {
                case '"' -> resultado.append("\\\"");
                case '\\' -> resultado.append("\\\\");
                case '\n' -> resultado.append("\\n");
                case '\r' -> resultado.append("\\r");
                case '\t' -> resultado.append("\\t");
                default -> {
                    if (c < 0x20) {
                        resultado.append(String.format("\\u%04x", (int) c));
                    } else {
                        resultado.append(c);
                    }
                }
            }
        }
        return resultado.toString();
    }
}

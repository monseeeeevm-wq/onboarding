package com.banco.onboarding.security;

import java.io.ByteArrayOutputStream;

final class Base32 {

    private static final String ALFABETO = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private Base32() {
    }

    static String codificar(byte[] datos) {
        StringBuilder resultado = new StringBuilder();
        int buffer = 0;
        int bitsEnBuffer = 0;
        for (byte b : datos) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsEnBuffer += 8;
            while (bitsEnBuffer >= 5) {
                resultado.append(ALFABETO.charAt((buffer >> (bitsEnBuffer - 5)) & 31));
                bitsEnBuffer -= 5;
            }
        }
        if (bitsEnBuffer > 0) {
            resultado.append(ALFABETO.charAt((buffer << (5 - bitsEnBuffer)) & 31));
        }
        return resultado.toString();
    }

    static byte[] decodificar(String texto) {
        String limpio = texto.trim().replace("=", "").replace(" ", "").toUpperCase();
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        int buffer = 0;
        int bitsEnBuffer = 0;
        for (char c : limpio.toCharArray()) {
            int valor = ALFABETO.indexOf(c);
            if (valor < 0) {
                throw new IllegalArgumentException("Secreto inválido");
            }
            buffer = (buffer << 5) | valor;
            bitsEnBuffer += 5;
            if (bitsEnBuffer >= 8) {
                salida.write((buffer >> (bitsEnBuffer - 8)) & 0xFF);
                bitsEnBuffer -= 8;
            }
        }
        return salida.toByteArray();
    }
}
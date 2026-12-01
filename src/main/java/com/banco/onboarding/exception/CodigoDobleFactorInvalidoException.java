package com.banco.onboarding.exception;

public class CodigoDobleFactorInvalidoException extends RuntimeException {

    public CodigoDobleFactorInvalidoException() {
        super("El código de verificación no es válido");
    }
}
package com.banco.onboarding.exception;

public class TokenInvalidoException extends RuntimeException {

    public TokenInvalidoException() {
        super("El token no es válido o ha expirado");
    }
}
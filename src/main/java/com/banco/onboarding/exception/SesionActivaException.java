package com.banco.onboarding.exception;

import com.banco.onboarding.entity.Dispositivo;

public class SesionActivaException extends RuntimeException {

    private final Dispositivo dispositivo;

    public SesionActivaException(Dispositivo dispositivo) {
        super("Ya existe una sesión activa para este usuario");
        this.dispositivo = dispositivo;
    }

    public Dispositivo getDispositivo() {
        return dispositivo;
    }
}
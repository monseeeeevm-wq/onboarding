package com.banco.onboarding.dto;

public record LoginResponse(String tokenTemporal, PasoAutenticacion siguientePaso) {

    @Override
    public String toString() {
        return "LoginResponse[siguientePaso=" + siguientePaso + ", tokenTemporal=****]";
    }
}
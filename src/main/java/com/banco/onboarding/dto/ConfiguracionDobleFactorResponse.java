package com.banco.onboarding.dto;

public record ConfiguracionDobleFactorResponse(String secreto, String uriOtpauth) {

    @Override
    public String toString() {
        return "ConfiguracionDobleFactorResponse[secreto=****, uriOtpauth=****]";
    }
}
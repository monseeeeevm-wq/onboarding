package com.banco.onboarding.dto;

import jakarta.validation.constraints.NotBlank;

public record ConfiguracionDobleFactorRequest(
        @NotBlank(message = "El token temporal es obligatorio")
        String tokenTemporal
) {

    @Override
    public String toString() {
        return "ConfiguracionDobleFactorRequest[tokenTemporal=****]";
    }
}
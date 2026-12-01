package com.banco.onboarding.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerificacionDobleFactorRequest(
        @NotBlank(message = "El token temporal es obligatorio")
        String tokenTemporal,
        @NotBlank(message = "El código es obligatorio")
        @Pattern(regexp = "\\d{6}", message = "El código debe tener 6 dígitos")
        String codigo,
        boolean cerrarSesionAnterior
) {

    @Override
    public String toString() {
        return "VerificacionDobleFactorRequest[cerrarSesionAnterior=" + cerrarSesionAnterior + ", datos=****]";
    }
}
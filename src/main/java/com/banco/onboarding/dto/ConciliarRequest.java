package com.banco.onboarding.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ConciliarRequest(
        @NotBlank(message = "La llave de la operación es obligatoria")
        @Pattern(regexp = "^[A-Za-z0-9-]{8,40}$", message = "La llave de la operación no tiene un formato válido")
        String llave
) {
}

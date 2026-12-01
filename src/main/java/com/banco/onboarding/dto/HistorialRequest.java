package com.banco.onboarding.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record HistorialRequest(
        @Min(value = 0, message = "La página no puede ser negativa")
        Integer pagina,
        @Min(value = 1, message = "El tamaño mínimo es 1")
        @Max(value = 50, message = "El tamaño máximo es 50")
        Integer tamanio
) {
}

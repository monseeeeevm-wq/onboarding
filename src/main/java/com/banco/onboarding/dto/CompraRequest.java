package com.banco.onboarding.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record CompraRequest(
        @NotBlank(message = "La llave de la operación es obligatoria")
        @Pattern(regexp = "^[A-Za-z0-9-]{8,40}$", message = "La llave de la operación no tiene un formato válido")
        String llave,
        @NotNull(message = "El servicio es obligatorio")
        @Positive(message = "El servicio no es válido")
        Integer idServicio,
        @NotNull(message = "El producto es obligatorio")
        @Positive(message = "El producto no es válido")
        Integer idProducto,
        @Pattern(regexp = "^[A-Za-z0-9]{0,100}$", message = "La referencia solo puede tener letras y números")
        String referencia,
        @NotNull(message = "El monto es obligatorio")
        @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
        @Digits(integer = 8, fraction = 2, message = "El monto no es válido")
        BigDecimal monto
) {
}

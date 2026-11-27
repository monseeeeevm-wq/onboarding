package com.banco.onboarding.dto;

import com.banco.onboarding.entity.Dispositivo;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record LoginRequest(
        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        String correo,
        @NotBlank(message = "La contraseña es obligatoria")
        String password,
        @NotNull(message = "El dispositivo es obligatorio")
        Dispositivo dispositivo
) {

    @Override
    public String toString() {
        return "LoginRequest[correo=" + correo + ", dispositivo=" + dispositivo + ", password=****]";
    }
}
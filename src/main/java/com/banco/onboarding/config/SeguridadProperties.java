package com.banco.onboarding.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "seguridad.jwt")
public record SeguridadProperties(
        @NotBlank @Size(min = 32) String secreto,
        @Positive int expiracionMinutos
) {

    @Override
    public String toString() {
        return "SeguridadProperties[secreto=****, expiracionMinutos=" + expiracionMinutos + "]";
    }
}
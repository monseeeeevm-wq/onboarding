package com.banco.onboarding.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "gestopago")
public record GestopagoProperties(
        @NotBlank String baseUrl,
        @NotBlank String authenticatePath,
        @NotBlank String productListPath,
        @NotBlank String verifyReferencePath,
        @NotBlank String sendTxPath,
        @NotBlank String confirmTxPath,
        @NotBlank String idDistribuidor,
        @NotBlank String codigoDispositivo,
        @NotBlank String password,
        @NotBlank String aesKey,
        @NotBlank String aesIv,
        String apiKey,
        @NotBlank @Size(min = 3, max = 25) String unidad,
        @Positive int connectTimeoutMs,
        @Positive int readTimeoutMs,
        @Positive int transactionReadTimeoutMs
) {

    @Override
    public String toString() {
        return "GestopagoProperties[baseUrl=" + baseUrl
                + ", idDistribuidor=" + idDistribuidor
                + ", unidad=" + unidad
                + ", credenciales=****]";
    }
}
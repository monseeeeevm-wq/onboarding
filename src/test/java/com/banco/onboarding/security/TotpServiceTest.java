package com.banco.onboarding.security;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class TotpServiceTest {

    private static final String SECRETO_RFC = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    private TotpService servicioEn(long segundos) {
        return new TotpService(Clock.fixed(Instant.ofEpochSecond(segundos), ZoneOffset.UTC));
    }

    @Test
    void base32_codificaLosVectoresDelRfc4648() {
        assertThat(Base32.codificar("f".getBytes(StandardCharsets.UTF_8))).isEqualTo("MY");
        assertThat(Base32.codificar("foob".getBytes(StandardCharsets.UTF_8))).isEqualTo("MZXW6YQ");
        assertThat(Base32.codificar("foobar".getBytes(StandardCharsets.UTF_8))).isEqualTo("MZXW6YTBOI");
    }

    @Test
    void base32_decodificaLoCodificado() {
        byte[] original = "foobar".getBytes(StandardCharsets.UTF_8);

        assertThat(Base32.decodificar(Base32.codificar(original))).isEqualTo(original);
    }

    @Test
    void verificar_codigosDelRfc6238_sonAceptados() {
        assertThat(servicioEn(59).verificar(SECRETO_RFC, "287082")).isTrue();
        assertThat(servicioEn(1111111109L).verificar(SECRETO_RFC, "081804")).isTrue();
        assertThat(servicioEn(1234567890L).verificar(SECRETO_RFC, "005924")).isTrue();
        assertThat(servicioEn(2000000000L).verificar(SECRETO_RFC, "279037")).isTrue();
    }

    @Test
    void verificar_codigoDelPeriodoAnterior_seAcepta() {
        assertThat(servicioEn(1111111109L).verificar(SECRETO_RFC, "731029")).isTrue();
    }

    @Test
    void verificar_codigoDeHaceDosPeriodos_seRechaza() {
        assertThat(servicioEn(1111111109L).verificar(SECRETO_RFC, "150727")).isFalse();
    }

    @Test
    void verificar_codigoIncorrecto_seRechaza() {
        assertThat(servicioEn(1111111109L).verificar(SECRETO_RFC, "000000")).isFalse();
    }

    @Test
    void verificar_formatoInvalido_seRechaza() {
        TotpService servicio = servicioEn(1111111109L);

        assertThat(servicio.verificar(SECRETO_RFC, null)).isFalse();
        assertThat(servicio.verificar(SECRETO_RFC, "12345")).isFalse();
        assertThat(servicio.verificar(SECRETO_RFC, "abcdef")).isFalse();
    }

    @Test
    void generarSecreto_produceTreintaYDosCaracteresBase32() {
        String secreto = servicioEn(0).generarSecreto();

        assertThat(secreto).hasSize(32).matches("[A-Z2-7]+");
    }

    @Test
    void generarSecreto_dosVeces_noRepite() {
        TotpService servicio = servicioEn(0);

        assertThat(servicio.generarSecreto()).isNotEqualTo(servicio.generarSecreto());
    }

    @Test
    void construirUri_incluyeEmisorCuentaYSecretoCodificados() {
        String uri = servicioEn(0).construirUri("Onboarding Banco", "ana@correo.com", "ABC234");

        assertThat(uri).isEqualTo("otpauth://totp/Onboarding%20Banco:ana%40correo.com"
                + "?secret=ABC234&issuer=Onboarding%20Banco&algorithm=SHA1&digits=6&period=30");
    }
}
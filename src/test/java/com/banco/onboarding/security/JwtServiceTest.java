package com.banco.onboarding.security;

import com.banco.onboarding.config.SeguridadProperties;
import com.banco.onboarding.entity.Dispositivo;
import com.banco.onboarding.exception.TokenInvalidoException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String SEMILLA = "0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String OTRA_SEMILLA = "fedcba9876543210fedcba9876543210fedcba9876543210";
    private static final Instant AHORA = Instant.parse("2026-11-25T12:00:00Z");

    private JwtService servicio(String semilla, Instant instante) {
        String secreto = Base64.getEncoder().encodeToString(semilla.getBytes(StandardCharsets.UTF_8));
        return new JwtService(new SeguridadProperties(secreto, 30), Clock.fixed(instante, ZoneOffset.UTC));
    }

    private String manipular(String token) {
        int posicion = token.indexOf('.') + 5;
        char distinto = token.charAt(posicion) == 'A' ? 'B' : 'A';
        return token.substring(0, posicion) + distinto + token.substring(posicion + 1);
    }

    @Test
    void sesion_emitidaYValidada_recuperaSesionYUsuario() {
        JwtService jwt = servicio(SEMILLA, AHORA);
        UUID sesionId = UUID.randomUUID();

        String token = jwt.emitirSesion(sesionId, 7, jwt.calcularExpiracionSesion());
        JwtService.SesionJwt sesion = jwt.validarSesion(token);

        assertThat(sesion.sesionId()).isEqualTo(sesionId);
        assertThat(sesion.usuarioId()).isEqualTo(7);
    }

    @Test
    void desafio_emitidoYValidado_recuperaUsuarioYDispositivo() {
        JwtService jwt = servicio(SEMILLA, AHORA);

        JwtService.DesafioJwt desafio = jwt.validarDesafio(jwt.emitirDesafio(7, Dispositivo.MOVIL));

        assertThat(desafio.usuarioId()).isEqualTo(7);
        assertThat(desafio.dispositivo()).isEqualTo(Dispositivo.MOVIL);
    }

    @Test
    void tokenDeDesafio_usadoComoSesion_seRechaza() {
        JwtService jwt = servicio(SEMILLA, AHORA);
        String desafio = jwt.emitirDesafio(7, Dispositivo.WEB);

        assertThrows(TokenInvalidoException.class, () -> jwt.validarSesion(desafio));
    }

    @Test
    void tokenDeSesion_usadoComoDesafio_seRechaza() {
        JwtService jwt = servicio(SEMILLA, AHORA);
        String sesion = jwt.emitirSesion(UUID.randomUUID(), 7, jwt.calcularExpiracionSesion());

        assertThrows(TokenInvalidoException.class, () -> jwt.validarDesafio(sesion));
    }

    @Test
    void tokenExpirado_seRechaza() {
        JwtService emisor = servicio(SEMILLA, AHORA);
        String token = emisor.emitirSesion(UUID.randomUUID(), 7, emisor.calcularExpiracionSesion());
        JwtService validador = servicio(SEMILLA, AHORA.plusSeconds(31 * 60));

        assertThrows(TokenInvalidoException.class, () -> validador.validarSesion(token));
    }

    @Test
    void tokenManipulado_seRechaza() {
        JwtService jwt = servicio(SEMILLA, AHORA);
        String token = jwt.emitirSesion(UUID.randomUUID(), 7, jwt.calcularExpiracionSesion());

        assertThrows(TokenInvalidoException.class, () -> jwt.validarSesion(manipular(token)));
    }

    @Test
    void tokenFirmadoConOtraLlave_seRechaza() {
        JwtService emisor = servicio(OTRA_SEMILLA, AHORA);
        String token = emisor.emitirSesion(UUID.randomUUID(), 7, emisor.calcularExpiracionSesion());

        assertThrows(TokenInvalidoException.class, () -> servicio(SEMILLA, AHORA).validarSesion(token));
    }

    @Test
    void textoQueNoEsUnJwt_seRechaza() {
        JwtService jwt = servicio(SEMILLA, AHORA);

        assertThrows(TokenInvalidoException.class, () -> jwt.validarSesion("no-es-un-jwt"));
        assertThrows(TokenInvalidoException.class, () -> jwt.validarSesion(null));
    }
}
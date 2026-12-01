package com.banco.onboarding.security;

import com.banco.onboarding.config.SeguridadProperties;
import com.banco.onboarding.entity.Dispositivo;
import com.banco.onboarding.exception.TokenInvalidoException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private static final String CLAIM_TIPO = "tipo";
    private static final String CLAIM_DISPOSITIVO = "disp";
    private static final String TIPO_SESION = "SESION";
    private static final String TIPO_DESAFIO = "DESAFIO";
    private static final Duration VIGENCIA_DESAFIO = Duration.ofMinutes(5);

    private final SecretKey llave;
    private final Duration vigenciaSesion;
    private final Clock reloj;

    public JwtService(SeguridadProperties properties, Clock reloj) {
        this.llave = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.secreto()));
        this.vigenciaSesion = Duration.ofMinutes(properties.expiracionMinutos());
        this.reloj = reloj;
    }

    public record SesionJwt(UUID sesionId, Integer usuarioId) {
    }

    public record DesafioJwt(Integer usuarioId, Dispositivo dispositivo) {
    }

    public Instant calcularExpiracionSesion() {
        return reloj.instant().plus(vigenciaSesion);
    }

    public String emitirSesion(UUID sesionId, Integer usuarioId, Instant expira) {
        return construir(sesionId.toString(), TIPO_SESION, usuarioId, null, expira);
    }

    public String emitirDesafio(Integer usuarioId, Dispositivo dispositivo) {
        return construir(UUID.randomUUID().toString(), TIPO_DESAFIO, usuarioId, dispositivo,
                reloj.instant().plus(VIGENCIA_DESAFIO));
    }

    public SesionJwt validarSesion(String token) {
        Claims claims = leer(token, TIPO_SESION);
        try {
            return new SesionJwt(UUID.fromString(claims.getId()), Integer.valueOf(claims.getSubject()));
        } catch (IllegalArgumentException e) {
            throw new TokenInvalidoException();
        }
    }

    public DesafioJwt validarDesafio(String token) {
        Claims claims = leer(token, TIPO_DESAFIO);
        try {
            return new DesafioJwt(Integer.valueOf(claims.getSubject()),
                    Dispositivo.valueOf(claims.get(CLAIM_DISPOSITIVO, String.class)));
        } catch (IllegalArgumentException e) {
            throw new TokenInvalidoException();
        }
    }

    private String construir(String id, String tipo, Integer usuarioId, Dispositivo dispositivo, Instant expira) {
        JwtBuilder constructor = Jwts.builder()
                .id(id)
                .subject(String.valueOf(usuarioId))
                .claim(CLAIM_TIPO, tipo)
                .issuedAt(Date.from(reloj.instant()))
                .expiration(Date.from(expira));
        if (dispositivo != null) {
            constructor.claim(CLAIM_DISPOSITIVO, dispositivo.name());
        }
        return constructor.signWith(llave).compact();
    }

    private Claims leer(String token, String tipoEsperado) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(llave)
                    .clock(() -> Date.from(reloj.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            if (!tipoEsperado.equals(claims.get(CLAIM_TIPO, String.class))) {
                throw new TokenInvalidoException();
            }
            return claims;
        } catch (JwtException | IllegalArgumentException e) {
            throw new TokenInvalidoException();
        }
    }
}
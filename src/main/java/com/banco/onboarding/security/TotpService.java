package com.banco.onboarding.security;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.OptionalLong;

@Service
@RequiredArgsConstructor
public class TotpService {

    private static final int BYTES_SECRETO = 20;
    private static final int DIGITOS = 6;
    private static final int PERIODO_SEGUNDOS = 30;
    private static final int VENTANA = 1;
    private static final String ALGORITMO_HMAC = "HmacSHA1";

    private final Clock reloj;
    private final SecureRandom aleatorio = new SecureRandom();

    public String generarSecreto() {
        byte[] bytes = new byte[BYTES_SECRETO];
        aleatorio.nextBytes(bytes);
        return Base32.codificar(bytes);
    }

    public String construirUri(String emisor, String cuenta, String secreto) {
        String etiqueta = codificarUrl(emisor) + ":" + codificarUrl(cuenta);
        return "otpauth://totp/" + etiqueta
                + "?secret=" + secreto
                + "&issuer=" + codificarUrl(emisor)
                + "&algorithm=SHA1&digits=" + DIGITOS
                + "&period=" + PERIODO_SEGUNDOS;
    }

    public boolean verificar(String secreto, String codigo) {
        return contadorCoincidente(secreto, codigo).isPresent();
    }

    public OptionalLong contadorCoincidente(String secreto, String codigo) {
        if (codigo == null || !codigo.matches("\\d{" + DIGITOS + "}")) {
            return OptionalLong.empty();
        }
        byte[] clave = Base32.decodificar(secreto);
        long contadorActual = reloj.instant().getEpochSecond() / PERIODO_SEGUNDOS;
        long coincidente = -1;
        for (int desfase = -VENTANA; desfase <= VENTANA; desfase++) {
            long contador = contadorActual + desfase;
            String esperado = generarCodigo(clave, contador);
            if (MessageDigest.isEqual(
                    esperado.getBytes(StandardCharsets.UTF_8), codigo.getBytes(StandardCharsets.UTF_8))) {
                coincidente = contador;
            }
        }
        return coincidente < 0 ? OptionalLong.empty() : OptionalLong.of(coincidente);
    }

    String generarCodigo(byte[] clave, long contador) {
        try {
            Mac mac = Mac.getInstance(ALGORITMO_HMAC);
            mac.init(new SecretKeySpec(clave, ALGORITMO_HMAC));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(contador).array());
            int desplazamiento = hash[hash.length - 1] & 0x0F;
            int binario = ((hash[desplazamiento] & 0x7F) << 24)
                    | ((hash[desplazamiento + 1] & 0xFF) << 16)
                    | ((hash[desplazamiento + 2] & 0xFF) << 8)
                    | (hash[desplazamiento + 3] & 0xFF);
            int modulo = (int) Math.pow(10, DIGITOS);
            return String.format("%0" + DIGITOS + "d", binario % modulo);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No fue posible calcular el código de verificación");
        }
    }

    private String codificarUrl(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
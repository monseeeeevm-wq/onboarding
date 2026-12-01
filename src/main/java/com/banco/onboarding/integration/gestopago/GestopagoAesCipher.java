package com.banco.onboarding.integration.gestopago;

import com.banco.onboarding.config.GestopagoProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;

@Component
public class GestopagoAesCipher {

    private static final String TRANSFORMACION = "AES/CBC/PKCS5Padding";
    private static final String ALGORITMO = "AES";
    private static final int BYTES_LLAVE = 32;
    private static final int BYTES_VECTOR = 16;

    private final SecretKeySpec llave;
    private final IvParameterSpec vector;

    public GestopagoAesCipher(GestopagoProperties properties) {
        byte[] bytesLlave = decodificar(properties.aesKey());
        byte[] bytesVector = decodificar(properties.aesIv());
        if (bytesLlave.length != BYTES_LLAVE || bytesVector.length != BYTES_VECTOR) {
            throw new IllegalStateException("La configuración de cifrado de Gestopago es inválida");
        }
        this.llave = new SecretKeySpec(bytesLlave, ALGORITMO);
        this.vector = new IvParameterSpec(bytesVector);
    }

    public String cifrar(String textoPlano) {
        try {
            Cipher cipher = iniciar(Cipher.ENCRYPT_MODE);
            byte[] cifrado = cipher.doFinal(textoPlano.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(cifrado);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No fue posible cifrar la solicitud para el proveedor");
        }
    }

    public String descifrar(String textoCifrado) {
        try {
            Cipher cipher = iniciar(Cipher.DECRYPT_MODE);
            byte[] plano = cipher.doFinal(Base64.getDecoder().decode(textoCifrado));
            return new String(plano, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("No fue posible descifrar el mensaje del proveedor");
        }
    }

    private Cipher iniciar(int modo) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(TRANSFORMACION);
        cipher.init(modo, llave, vector);
        return cipher;
    }

    private byte[] decodificar(String base64) {
        try {
            return Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("La configuración de cifrado de Gestopago es inválida");
        }
    }
}
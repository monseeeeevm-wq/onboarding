package com.banco.onboarding.integration.gestopago;

import com.banco.onboarding.config.GestopagoProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GestopagoAesCipherTest {

    private static final String LLAVE = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";
    private static final String VECTOR = "AAECAwQFBgcICQoLDA0ODw==";
    private static final String TEXTO_PLANO =
            "{\"idServicio\":79,\"idProducto\":209,\"referencia\":\"40425475190118187271\",\"montoPago\":9999}";
    private static final String TEXTO_CIFRADO =
            "xuhm1F/0Dz/cwCWWBNtq+4Zj4cQy38VNZe6WMvWyvYPF6rcYozW7yzuQQTSwE5YhjEAwQmeWiAo6NJ6jDdQC/ndtcxCKDmbWgUBrOHln4fD9/1/xqsIq8oT+P+rNp1hT";

    private GestopagoProperties propiedades(String llave, String vector) {
        return new GestopagoProperties("https://proveedor.test", "/a", "/p", "/v", "/s", "/c",
                "1", "d", "x", llave, vector, null, "ONBOARDING", 1000, 2000, 70000);
    }

    @Test
    void cifrar_conLlaveYVectorConocidos_coincideConElResultadoEstandarDeOpenssl() {
        GestopagoAesCipher cipher = new GestopagoAesCipher(propiedades(LLAVE, VECTOR));

        assertThat(cipher.cifrar(TEXTO_PLANO)).isEqualTo(TEXTO_CIFRADO);
    }

    @Test
    void descifrar_deLoCifrado_recuperaElTextoOriginal() {
        GestopagoAesCipher cipher = new GestopagoAesCipher(propiedades(LLAVE, VECTOR));

        assertThat(cipher.descifrar(cipher.cifrar(TEXTO_PLANO))).isEqualTo(TEXTO_PLANO);
    }

    @Test
    void descifrar_textoQueNoEsBase64_lanzaExcepcion() {
        GestopagoAesCipher cipher = new GestopagoAesCipher(propiedades(LLAVE, VECTOR));

        assertThrows(IllegalStateException.class, () -> cipher.descifrar("###no-es-base64###"));
    }

    @Test
    void constructor_llaveDeLongitudIncorrecta_lanzaExcepcion() {
        String llaveCorta = "AAECAwQFBgcICQoLDA0ODw==";

        assertThrows(IllegalStateException.class, () -> new GestopagoAesCipher(propiedades(llaveCorta, VECTOR)));
    }

    @Test
    void constructor_configuracionQueNoEsBase64_lanzaExcepcion() {
        assertThrows(IllegalStateException.class, () -> new GestopagoAesCipher(propiedades("###", VECTOR)));
    }
}
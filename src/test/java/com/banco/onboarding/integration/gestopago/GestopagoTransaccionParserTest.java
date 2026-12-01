package com.banco.onboarding.integration.gestopago;

import com.banco.onboarding.exception.GestopagoRespuestaException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GestopagoTransaccionParserTest {

    private final GestopagoXmlParser parser = new GestopagoXmlParser();

    @Test
    void parsearTransaccion_envioExitoso_devuelveCodigoFolioYAutorizacion() {
        String xml = """
                <?xml version='1.0' encoding='UTF-8'?>
                <RESPONSE>
                    <ID_TX>291620941</ID_TX>
                    <NUM_AUTORIZACION>100074211</NUM_AUTORIZACION>
                    <SALDO>154997.91</SALDO>
                    <MONTO>937.99</MONTO>
                    <MENSAJE><CODIGO>01</CODIGO><TEXTO>Operacion realizada con exito</TEXTO><REFERENCIA>25720381</REFERENCIA></MENSAJE>
                </RESPONSE>
                """;

        RespuestaTransaccion respuesta = parser.parsearTransaccion(xml);

        assertThat(respuesta.codigo()).isEqualTo("01");
        assertThat(respuesta.idTx()).isEqualTo(291620941L);
        assertThat(respuesta.numAutorizacion()).isEqualTo("100074211");
    }

    @Test
    void parsearTransaccion_confirmacionAplicada_leeElFolioDentroDelMensaje() {
        String xml = """
                <RESPONSE>
                    <NUM_AUTORIZACION>100024988</NUM_AUTORIZACION>
                    <MENSAJE>
                        <CODIGO>06</CODIGO>
                        <TEXTO>La transaccion fue aplicada exitosamente.</TEXTO>
                        <ID_TX>291437188</ID_TX>
                    </MENSAJE>
                </RESPONSE>
                """;

        RespuestaTransaccion respuesta = parser.parsearTransaccion(xml);

        assertThat(respuesta.codigo()).isEqualTo("06");
        assertThat(respuesta.idTx()).isEqualTo(291437188L);
        assertThat(respuesta.numAutorizacion()).isEqualTo("100024988");
    }

    @Test
    void parsearTransaccion_tiempoAgotado_devuelveCodigo82SinFolio() {
        String xml = """
                <RESPONSE>
                    <NUM_AUTORIZACION>-1</NUM_AUTORIZACION>
                    <MENSAJE><CODIGO>82</CODIGO><TEXTO>Tiempo de espera alcanzado</TEXTO></MENSAJE>
                </RESPONSE>
                """;

        RespuestaTransaccion respuesta = parser.parsearTransaccion(xml);

        assertThat(respuesta.codigo()).isEqualTo("82");
        assertThat(respuesta.idTx()).isNull();
    }

    @Test
    void parsearTransaccion_xmlMalFormado_lanzaExcepcionConCodigoDeXmlInvalido() {
        GestopagoRespuestaException error =
                assertThrows(GestopagoRespuestaException.class, () -> parser.parsearTransaccion("<RESPONSE><MENSAJE>"));

        assertThat(error.getCodigoProveedor()).isEqualTo("XML_INVALIDO");
    }

    @Test
    void parsearTransaccion_sinMensaje_lanzaExcepcion() {
        assertThrows(GestopagoRespuestaException.class, () -> parser.parsearTransaccion("<RESPONSE></RESPONSE>"));
    }

    @Test
    void parsearTransaccion_xmlConDoctype_seRechazaPorSeguridad() {
        String xml = "<?xml version='1.0'?><!DOCTYPE x [<!ENTITY e SYSTEM 'file:///etc/passwd'>]>"
                + "<RESPONSE><MENSAJE><CODIGO>01</CODIGO></MENSAJE></RESPONSE>";

        assertThrows(GestopagoRespuestaException.class, () -> parser.parsearTransaccion(xml));
    }

    @Test
    void toString_deLaRespuesta_noIncluyeElXmlCompleto() {
        RespuestaTransaccion respuesta = new RespuestaTransaccion("01", "ok", 1L, "9", "<RESPONSE><SALDO>999</SALDO></RESPONSE>");

        assertThat(respuesta.toString()).doesNotContain("SALDO");
    }
}

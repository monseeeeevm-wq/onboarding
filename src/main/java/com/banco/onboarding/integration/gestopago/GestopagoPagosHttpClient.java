package com.banco.onboarding.integration.gestopago;

import com.banco.onboarding.config.GestopagoProperties;
import com.banco.onboarding.exception.GestopagoAutenticacionException;
import com.banco.onboarding.exception.GestopagoComunicacionException;
import com.banco.onboarding.exception.GestopagoException;
import com.banco.onboarding.exception.GestopagoRespuestaException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Component
public class GestopagoPagosHttpClient implements GestopagoPagosClient {

    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String OPERACION_ENVIO = "sendTx";
    private static final String OPERACION_CONFIRMACION = "confirmTx";
    private static final String ENCABEZADO_API_KEY = "X-API-Key";

    private final RestClient restClient;
    private final GestopagoProperties properties;
    private final GestopagoTokenProvider tokenProvider;
    private final GestopagoAesCipher cipher;
    private final GestopagoXmlParser parser;
    private final Clock reloj;

    public GestopagoPagosHttpClient(RestClient restClient, GestopagoProperties properties,
                                    GestopagoTokenProvider tokenProvider, GestopagoAesCipher cipher,
                                    GestopagoXmlParser parser, Clock reloj) {
        this.restClient = restClient.mutate().requestFactory(fabricaTransacciones(properties)).build();
        this.properties = properties;
        this.tokenProvider = tokenProvider;
        this.cipher = cipher;
        this.parser = parser;
        this.reloj = reloj;
    }

    @Override
    public RespuestaTransaccion enviarPago(PagoGestopago pago) {
        return invocar(properties.sendTxPath(), pago, OPERACION_ENVIO);
    }

    @Override
    public RespuestaTransaccion confirmarPago(PagoGestopago pago) {
        return invocar(properties.confirmTxPath(), pago, OPERACION_CONFIRMACION);
    }

    private static JdkClientHttpRequestFactory fabricaTransacciones(GestopagoProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.connectTimeoutMs()))
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(httpClient);
        fabrica.setReadTimeout(Duration.ofMillis(properties.transactionReadTimeoutMs()));
        return fabrica;
    }

    private RespuestaTransaccion invocar(String ruta, PagoGestopago pago, String operacion) {
        long inicio = System.nanoTime();
        log.info("Gestopago {}: inicio de la invocación", operacion);
        try {
            String token = tokenProvider.obtenerToken();
            RespuestaTransaccion respuesta;
            try {
                respuesta = ejecutar(ruta, pago, token, operacion);
            } catch (GestopagoAutenticacionException e) {
                tokenProvider.invalidar(token);
                respuesta = ejecutar(ruta, pago, tokenProvider.obtenerToken(), operacion);
            }
            log.info("Gestopago {}: fin con código {} en {} ms", operacion, respuesta.codigo(), milisDesde(inicio));
            return respuesta;
        } catch (GestopagoException e) {
            log.error("Gestopago {}: fin con error tras {} ms ({})",
                    operacion, milisDesde(inicio), e.getClass().getSimpleName());
            throw e;
        }
    }

    private RespuestaTransaccion ejecutar(String ruta, PagoGestopago pago, String token, String operacion) {
        MultiValueMap<String, String> formulario = new LinkedMultiValueMap<>();
        formulario.add("random", String.valueOf(reloj.millis()));
        formulario.add("signed", cipher.cifrar(construirPayload(pago)));
        try {
            RestClient.RequestBodySpec peticion = restClient.post()
                    .uri(ruta)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED);
            if (properties.apiKey() != null && !properties.apiKey().isBlank()) {
                peticion = peticion.header(ENCABEZADO_API_KEY, properties.apiKey());
            }
            byte[] cuerpo = peticion.body(formulario).retrieve().body(byte[].class);
            String xml = cuerpo == null ? "" : new String(cuerpo, StandardCharsets.UTF_8);
            return parser.parsearTransaccion(xml);
        } catch (RestClientResponseException e) {
            throw traducir(e);
        } catch (ResourceAccessException e) {
            throw GestopagoErrores.deRed(e, operacion);
        } catch (RestClientException e) {
            throw new GestopagoComunicacionException(operacion);
        }
    }

    private String construirPayload(PagoGestopago pago) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("idServicio", pago.idServicio());
        datos.put("idProducto", pago.idProducto());
        datos.put("telefono", pago.telefono());
        datos.put("horaLocal", FORMATO_HORA.format(LocalDateTime.now(reloj.withZone(ZONA))));
        datos.put("upc", pago.upc());
        datos.put("unidad", properties.unidad());
        if (pago.referencia() != null && !pago.referencia().isBlank()) {
            datos.put("referencia", pago.referencia());
        }
        datos.put("montoPago", pago.monto());
        return JsonSimple.escribir(datos);
    }

    private GestopagoException traducir(RestClientResponseException error) {
        int estado = error.getStatusCode().value();
        if (estado == 401 || estado == 403) {
            return new GestopagoAutenticacionException();
        }
        return new GestopagoRespuestaException("El proveedor respondió con HTTP " + estado, "HTTP_" + estado);
    }

    private long milisDesde(long inicioNanos) {
        return (System.nanoTime() - inicioNanos) / 1_000_000;
    }
}

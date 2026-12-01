package com.banco.onboarding.service;

import com.banco.onboarding.dto.CompraRequest;
import com.banco.onboarding.dto.CompraResponse;
import com.banco.onboarding.dto.ConciliarRequest;
import com.banco.onboarding.dto.HistorialRequest;
import com.banco.onboarding.entity.Compra;
import com.banco.onboarding.entity.EstadoCompra;
import com.banco.onboarding.entity.Usuario;
import com.banco.onboarding.exception.GestopagoAutenticacionException;
import com.banco.onboarding.exception.GestopagoComunicacionException;
import com.banco.onboarding.exception.GestopagoRespuestaException;
import com.banco.onboarding.exception.GestopagoTimeoutException;
import com.banco.onboarding.exception.ReglaNegocioException;
import com.banco.onboarding.integration.gestopago.GestopagoClient;
import com.banco.onboarding.integration.gestopago.GestopagoPagosClient;
import com.banco.onboarding.integration.gestopago.PagoGestopago;
import com.banco.onboarding.integration.gestopago.ProductoGestopago;
import com.banco.onboarding.integration.gestopago.RespuestaTransaccion;
import com.banco.onboarding.repository.CompraRepository;
import com.banco.onboarding.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CompraServiceTest {

    private static final Instant AHORA = Instant.parse("2026-11-29T18:00:00Z");
    private static final String LLAVE = "llave-12345678";

    @Mock
    private CompraRepository compraRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private GestopagoClient gestopagoClient;
    @Mock
    private GestopagoPagosClient pagosClient;

    private CompraService servicio;

    @BeforeEach
    void preparar() {
        servicio = new CompraService(compraRepository, usuarioRepository, gestopagoClient, pagosClient,
                Clock.fixed(AHORA, ZoneOffset.UTC));
        Usuario usuario = new Usuario();
        usuario.setId(7);
        usuario.setTelefono("4771234567");
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario));
        when(compraRepository.findByUsuarioIdAndLlave(anyInt(), anyString())).thenReturn(Optional.empty());
        when(compraRepository.saveAndFlush(any(Compra.class))).thenAnswer(invocacion -> {
            Compra compra = invocacion.getArgument(0);
            if (compra.getId() == null) {
                compra.setId(1L);
            }
            return compra;
        });
        when(gestopagoClient.obtenerCatalogo()).thenReturn(List.of(producto()));
    }

    private ProductoGestopago producto() {
        return new ProductoGestopago(166, "Zeta Gas", 597, "Zeta Gas", 5, new BigDecimal("100.00"), "b", false, "");
    }

    private CompraRequest solicitud(String monto) {
        return new CompraRequest(LLAVE, 166, 597, "9731204028806", new BigDecimal(monto));
    }

    private RespuestaTransaccion respuesta(String codigo, Long idTx, String autorizacion) {
        return new RespuestaTransaccion(codigo, "texto", idTx, autorizacion, "<RESPONSE/>");
    }

    private Compra compraPorConciliar(LocalDateTime creada) {
        Compra compra = new Compra();
        compra.setId(5L);
        compra.setUsuarioId(7);
        compra.setLlave(LLAVE);
        compra.setIdServicio(166);
        compra.setIdProducto(597);
        compra.setServicio("Zeta Gas");
        compra.setProducto("Zeta Gas");
        compra.setMonto(new BigDecimal("150.00"));
        compra.setUpc("OB0000000005");
        compra.setEstado(EstadoCompra.POR_CONCILIAR);
        compra.setFechaCreacion(creada);
        return compra;
    }

    @Test
    void comprar_respuestaExitosa_quedaExitosaConFolioYAutorizacion() {
        when(pagosClient.enviarPago(any())).thenReturn(respuesta("01", 291620941L, "100074211"));

        CompraResponse resultado = servicio.comprar(7, solicitud("937.99"));

        assertThat(resultado.estado()).isEqualTo(EstadoCompra.EXITOSA);
        assertThat(resultado.folio()).isEqualTo(291620941L);
        assertThat(resultado.autorizacion()).isEqualTo("100074211");
        assertThat(resultado.codigoProveedor()).isEqualTo("01");
        verify(pagosClient, never()).confirmarPago(any());
    }

    @Test
    void comprar_enviaAlProveedorElUpcDerivadoDelIdYElTelefonoDelUsuario() {
        when(pagosClient.enviarPago(any())).thenReturn(respuesta("01", 1L, "9"));

        servicio.comprar(7, solicitud("150.00"));

        ArgumentCaptor<PagoGestopago> captor = ArgumentCaptor.forClass(PagoGestopago.class);
        verify(pagosClient).enviarPago(captor.capture());
        assertThat(captor.getValue().upc()).isEqualTo("OB0000000001");
        assertThat(captor.getValue().telefono()).isEqualTo("4771234567");
        assertThat(captor.getValue().monto()).isEqualByComparingTo("150.00");
        assertThat(captor.getValue().idProducto()).isEqualTo(597);
    }

    @Test
    void comprar_llaveRepetida_devuelveLaCompraExistenteSinLlamarAlProveedor() {
        Compra existente = compraPorConciliar(LocalDateTime.ofInstant(AHORA, ZoneOffset.UTC));
        existente.setEstado(EstadoCompra.EXITOSA);
        when(compraRepository.findByUsuarioIdAndLlave(7, LLAVE)).thenReturn(Optional.of(existente));

        CompraResponse resultado = servicio.comprar(7, solicitud("150.00"));

        assertThat(resultado.id()).isEqualTo(5L);
        assertThat(resultado.estado()).isEqualTo(EstadoCompra.EXITOSA);
        verify(pagosClient, never()).enviarPago(any());
        verify(gestopagoClient, never()).obtenerCatalogo();
    }

    @Test
    void comprar_productoFueraDelCatalogo_lanzaReglaNegocioYNoLlamaAlProveedor() {
        CompraRequest inexistente = new CompraRequest(LLAVE, 166, 999, null, new BigDecimal("150.00"));

        assertThrows(ReglaNegocioException.class, () -> servicio.comprar(7, inexistente));

        verify(pagosClient, never()).enviarPago(any());
        verify(compraRepository, never()).saveAndFlush(any(Compra.class));
    }

    @Test
    void comprar_montoMenorAlMinimo_lanzaReglaNegocioYNoLlamaAlProveedor() {
        assertThrows(ReglaNegocioException.class, () -> servicio.comprar(7, solicitud("50.00")));

        verify(pagosClient, never()).enviarPago(any());
        verify(compraRepository, never()).saveAndFlush(any(Compra.class));
    }

    @Test
    void comprar_proveedorRechaza_quedaRechazadaConCodigoYSinFolio() {
        when(pagosClient.enviarPago(any())).thenReturn(respuesta("05", null, "-1"));

        CompraResponse resultado = servicio.comprar(7, solicitud("150.00"));

        assertThat(resultado.estado()).isEqualTo(EstadoCompra.RECHAZADA);
        assertThat(resultado.codigoProveedor()).isEqualTo("05");
        assertThat(resultado.folio()).isNull();
        assertThat(resultado.autorizacion()).isNull();
    }

    @Test
    void comprar_codigoDeDuplicado_quedaRechazadaSinTomarElFolioAjeno() {
        when(pagosClient.enviarPago(any())).thenReturn(respuesta("06", 291437188L, "100024988"));

        CompraResponse resultado = servicio.comprar(7, solicitud("150.00"));

        assertThat(resultado.estado()).isEqualTo(EstadoCompra.RECHAZADA);
        assertThat(resultado.folio()).isNull();
    }

    @Test
    void comprar_tiempoAgotadoDelProveedor_confirmaYQuedaExitosa() {
        when(pagosClient.enviarPago(any())).thenReturn(respuesta("82", null, "-1"));
        when(pagosClient.confirmarPago(any())).thenReturn(respuesta("06", 291437188L, "100024988"));

        CompraResponse resultado = servicio.comprar(7, solicitud("150.00"));

        assertThat(resultado.estado()).isEqualTo(EstadoCompra.EXITOSA);
        assertThat(resultado.folio()).isEqualTo(291437188L);
        verify(pagosClient, times(1)).enviarPago(any());
        verify(pagosClient, times(1)).confirmarPago(any());
    }

    @Test
    void comprar_timeoutDeRedSinConfirmacion_quedaPorConciliarYNoReintentaElPago() {
        when(pagosClient.enviarPago(any())).thenThrow(new GestopagoTimeoutException("sendTx"));
        when(pagosClient.confirmarPago(any())).thenThrow(new GestopagoComunicacionException("confirmTx"));

        CompraResponse resultado = servicio.comprar(7, solicitud("150.00"));

        assertThat(resultado.estado()).isEqualTo(EstadoCompra.POR_CONCILIAR);
        assertThat(resultado.codigoProveedor()).isEqualTo("SIN_RESPUESTA");
        verify(pagosClient, times(1)).enviarPago(any());
    }

    @Test
    void comprar_timeoutYConfirmacionQueNoDiceAplicada_quedaPorConciliar() {
        when(pagosClient.enviarPago(any())).thenThrow(new GestopagoTimeoutException("sendTx"));
        when(pagosClient.confirmarPago(any())).thenReturn(respuesta("99", null, "-1"));

        CompraResponse resultado = servicio.comprar(7, solicitud("150.00"));

        assertThat(resultado.estado()).isEqualTo(EstadoCompra.POR_CONCILIAR);
    }

    @Test
    void comprar_errorDeAutenticacion_quedaRechazadaYNoConfirma() {
        when(pagosClient.enviarPago(any())).thenThrow(new GestopagoAutenticacionException());

        CompraResponse resultado = servicio.comprar(7, solicitud("150.00"));

        assertThat(resultado.estado()).isEqualTo(EstadoCompra.RECHAZADA);
        assertThat(resultado.codigoProveedor()).isEqualTo("AUTENTICACION");
        verify(pagosClient, never()).confirmarPago(any());
    }

    @Test
    void comprar_errorDeServidorDelProveedor_quedaPorConciliar() {
        when(pagosClient.enviarPago(any())).thenThrow(new GestopagoRespuestaException("error", "HTTP_503"));
        when(pagosClient.confirmarPago(any())).thenThrow(new GestopagoTimeoutException("confirmTx"));

        CompraResponse resultado = servicio.comprar(7, solicitud("150.00"));

        assertThat(resultado.estado()).isEqualTo(EstadoCompra.POR_CONCILIAR);
        assertThat(resultado.codigoProveedor()).isEqualTo("HTTP_503");
    }

    @Test
    void comprar_errorDeSolicitudDelCliente_quedaRechazada() {
        when(pagosClient.enviarPago(any())).thenThrow(new GestopagoRespuestaException("error", "HTTP_400"));

        CompraResponse resultado = servicio.comprar(7, solicitud("150.00"));

        assertThat(resultado.estado()).isEqualTo(EstadoCompra.RECHAZADA);
    }

    @Test
    void conciliar_compraPorConciliarConfirmadaPorElProveedor_pasaAExitosa() {
        Compra compra = compraPorConciliar(LocalDateTime.ofInstant(AHORA.minusSeconds(3600), ZoneOffset.UTC));
        when(compraRepository.findByUsuarioIdAndLlave(7, LLAVE)).thenReturn(Optional.of(compra));
        when(pagosClient.confirmarPago(any())).thenReturn(respuesta("06", 291437188L, "100024988"));

        CompraResponse resultado = servicio.conciliar(7, new ConciliarRequest(LLAVE));

        assertThat(resultado.estado()).isEqualTo(EstadoCompra.EXITOSA);
        assertThat(resultado.folio()).isEqualTo(291437188L);
    }

    @Test
    void conciliar_ventanaDe24HorasVencida_lanzaReglaNegocioYNoConsultaAlProveedor() {
        Compra compra = compraPorConciliar(LocalDateTime.ofInstant(AHORA.minusSeconds(25 * 3600), ZoneOffset.UTC));
        when(compraRepository.findByUsuarioIdAndLlave(7, LLAVE)).thenReturn(Optional.of(compra));

        assertThrows(ReglaNegocioException.class, () -> servicio.conciliar(7, new ConciliarRequest(LLAVE)));

        verify(pagosClient, never()).confirmarPago(any());
    }

    @Test
    void conciliar_compraYaResuelta_laDevuelveSinConsultarAlProveedor() {
        Compra compra = compraPorConciliar(LocalDateTime.ofInstant(AHORA, ZoneOffset.UTC));
        compra.setEstado(EstadoCompra.RECHAZADA);
        when(compraRepository.findByUsuarioIdAndLlave(7, LLAVE)).thenReturn(Optional.of(compra));

        CompraResponse resultado = servicio.conciliar(7, new ConciliarRequest(LLAVE));

        assertThat(resultado.estado()).isEqualTo(EstadoCompra.RECHAZADA);
        verify(pagosClient, never()).confirmarPago(any());
    }

    @Test
    void historial_consultaSoloLasComprasExitosasDelUsuario() {
        Compra compra = compraPorConciliar(LocalDateTime.ofInstant(AHORA, ZoneOffset.UTC));
        compra.setEstado(EstadoCompra.EXITOSA);
        when(compraRepository.findByUsuarioIdAndEstado(eq(7), eq(EstadoCompra.EXITOSA), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(compra)));

        assertThat(servicio.historial(7, new HistorialRequest(null, null))).isNotNull();

        verify(compraRepository).findByUsuarioIdAndEstado(eq(7), eq(EstadoCompra.EXITOSA), any(Pageable.class));
    }
}

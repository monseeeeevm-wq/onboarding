package com.banco.onboarding.service;

import com.banco.onboarding.dto.CompraRequest;
import com.banco.onboarding.dto.CompraResponse;
import com.banco.onboarding.dto.ConciliarRequest;
import com.banco.onboarding.dto.HistorialRequest;
import com.banco.onboarding.dto.PaginaResponse;
import com.banco.onboarding.entity.Compra;
import com.banco.onboarding.entity.EstadoCompra;
import com.banco.onboarding.entity.Usuario;
import com.banco.onboarding.exception.GestopagoAutenticacionException;
import com.banco.onboarding.exception.GestopagoComunicacionException;
import com.banco.onboarding.exception.GestopagoException;
import com.banco.onboarding.exception.GestopagoRespuestaException;
import com.banco.onboarding.exception.GestopagoTimeoutException;
import com.banco.onboarding.exception.ReglaNegocioException;
import com.banco.onboarding.exception.UsuarioNoEncontradoException;
import com.banco.onboarding.integration.gestopago.GestopagoClient;
import com.banco.onboarding.integration.gestopago.GestopagoPagosClient;
import com.banco.onboarding.integration.gestopago.PagoGestopago;
import com.banco.onboarding.integration.gestopago.ProductoGestopago;
import com.banco.onboarding.integration.gestopago.RespuestaTransaccion;
import com.banco.onboarding.repository.CompraRepository;
import com.banco.onboarding.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompraService {

    private static final Duration VENTANA_CONFIRMACION = Duration.ofHours(24);
    private static final String CODIGO_EXITO = "01";
    private static final String CODIGO_APLICADA = "06";
    private static final String CODIGO_TIEMPO_AGOTADO = "82";
    private static final String CODIGO_AUTENTICACION = "AUTENTICACION";
    private static final String CODIGO_SIN_RESPUESTA = "SIN_RESPUESTA";
    private static final String CODIGO_XML_INVALIDO = "XML_INVALIDO";
    private static final String PREFIJO_HTTP_SERVIDOR = "HTTP_5";
    private static final int PAGINA_POR_DEFECTO = 0;
    private static final int TAMANIO_POR_DEFECTO = 10;

    private final CompraRepository compraRepository;
    private final UsuarioRepository usuarioRepository;
    private final GestopagoClient gestopagoClient;
    private final GestopagoPagosClient pagosClient;
    private final Clock reloj;

    public CompraResponse comprar(Integer usuarioId, CompraRequest solicitud) {
        String llave = normalizarLlave(solicitud.llave());
        Optional<Compra> existente = compraRepository.findByUsuarioIdAndLlave(usuarioId, llave);
        if (existente.isPresent()) {
            return CompraResponse.desde(existente.get());
        }
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new UsuarioNoEncontradoException(usuarioId));
        ProductoGestopago producto = validarProducto(solicitud);

        Compra compra;
        try {
            compra = compraRepository.saveAndFlush(nuevaCompra(usuarioId, llave, solicitud, producto));
        } catch (DataIntegrityViolationException e) {
            return compraRepository.findByUsuarioIdAndLlave(usuarioId, llave)
                    .map(CompraResponse::desde)
                    .orElseThrow(() -> e);
        }
        compra.setUpc(generarUpc(compra.getId()));
        compra = guardar(compra);

        PagoGestopago pago = aPago(compra, usuario);
        log.info("Compra {}: inicio de la operación con el proveedor", compra.getId());
        enviar(compra, pago);
        log.info("Compra {}: fin de la operación con estado {}", compra.getId(), compra.getEstado());
        return CompraResponse.desde(compra);
    }

    public CompraResponse conciliar(Integer usuarioId, ConciliarRequest solicitud) {
        Compra compra = compraRepository.findByUsuarioIdAndLlave(usuarioId, normalizarLlave(solicitud.llave()))
                .orElseThrow(() -> new ReglaNegocioException("No existe una compra con esa llave"));
        if (compra.getEstado() != EstadoCompra.POR_CONCILIAR) {
            return CompraResponse.desde(compra);
        }
        Duration transcurrido = Duration.between(compra.getFechaCreacion(), LocalDateTime.now(reloj));
        if (transcurrido.compareTo(VENTANA_CONFIRMACION) > 0) {
            throw new ReglaNegocioException(
                    "La ventana de 24 horas para confirmar con el proveedor ya venció; requiere revisión manual");
        }
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new UsuarioNoEncontradoException(usuarioId));
        intentarConfirmar(compra, aPago(compra, usuario));
        return CompraResponse.desde(compra);
    }

    public PaginaResponse<CompraResponse> historial(Integer usuarioId, HistorialRequest solicitud) {
        int pagina = solicitud.pagina() != null ? solicitud.pagina() : PAGINA_POR_DEFECTO;
        int tamanio = solicitud.tamanio() != null ? solicitud.tamanio() : TAMANIO_POR_DEFECTO;
        Pageable pageable = PageRequest.of(pagina, tamanio, Sort.by(Sort.Direction.DESC, "fechaCreacion"));
        Page<Compra> resultado = compraRepository.findByUsuarioIdAndEstado(usuarioId, EstadoCompra.EXITOSA, pageable);
        return PaginaResponse.desde(resultado.map(CompraResponse::desde));
    }

    private ProductoGestopago validarProducto(CompraRequest solicitud) {
        ProductoGestopago producto = gestopagoClient.obtenerCatalogo().stream()
                .filter(p -> p.idServicio().equals(solicitud.idServicio())
                        && p.idProducto().equals(solicitud.idProducto()))
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException("El producto seleccionado no existe en el catálogo"));
        if (solicitud.monto().compareTo(producto.precio()) < 0) {
            throw new ReglaNegocioException("El monto es menor al mínimo permitido para este producto");
        }
        return producto;
    }

    private Compra nuevaCompra(Integer usuarioId, String llave, CompraRequest solicitud, ProductoGestopago producto) {
        Compra compra = new Compra();
        compra.setUsuarioId(usuarioId);
        compra.setLlave(llave);
        compra.setIdServicio(producto.idServicio());
        compra.setIdProducto(producto.idProducto());
        compra.setServicio(producto.servicio());
        compra.setProducto(producto.producto());
        compra.setReferencia(solicitud.referencia() == null || solicitud.referencia().isBlank()
                ? null : solicitud.referencia().trim());
        compra.setMonto(solicitud.monto());
        compra.setEstado(EstadoCompra.PENDIENTE);
        compra.setFechaCreacion(LocalDateTime.now(reloj));
        return compra;
    }

    private PagoGestopago aPago(Compra compra, Usuario usuario) {
        return new PagoGestopago(compra.getIdServicio(), compra.getIdProducto(), usuario.getTelefono(),
                compra.getReferencia(), compra.getMonto(), compra.getUpc());
    }

    private void enviar(Compra compra, PagoGestopago pago) {
        try {
            aplicarEnvio(compra, pagosClient.enviarPago(pago), pago);
        } catch (GestopagoAutenticacionException e) {
            cerrar(compra, EstadoCompra.RECHAZADA, CODIGO_AUTENTICACION, null);
        } catch (GestopagoTimeoutException | GestopagoComunicacionException e) {
            cerrar(compra, EstadoCompra.POR_CONCILIAR, CODIGO_SIN_RESPUESTA, null);
            intentarConfirmar(compra, pago);
        } catch (GestopagoRespuestaException e) {
            if (esIncierta(e.getCodigoProveedor())) {
                cerrar(compra, EstadoCompra.POR_CONCILIAR, e.getCodigoProveedor(), null);
                intentarConfirmar(compra, pago);
            } else {
                cerrar(compra, EstadoCompra.RECHAZADA, e.getCodigoProveedor(), null);
            }
        }
    }

    private void aplicarEnvio(Compra compra, RespuestaTransaccion respuesta, PagoGestopago pago) {
        String codigo = respuesta.codigo();
        if (CODIGO_EXITO.equals(codigo)) {
            cerrar(compra, EstadoCompra.EXITOSA, codigo, respuesta);
        } else if (CODIGO_TIEMPO_AGOTADO.equals(codigo)) {
            cerrar(compra, EstadoCompra.POR_CONCILIAR, codigo, respuesta);
            intentarConfirmar(compra, pago);
        } else {
            cerrar(compra, EstadoCompra.RECHAZADA, codigo, respuesta);
        }
    }

    private void intentarConfirmar(Compra compra, PagoGestopago pago) {
        try {
            RespuestaTransaccion respuesta = pagosClient.confirmarPago(pago);
            if (CODIGO_APLICADA.equals(respuesta.codigo())) {
                cerrar(compra, EstadoCompra.EXITOSA, respuesta.codigo(), respuesta);
            }
        } catch (GestopagoException e) {
            log.warn("Compra {}: la confirmación con el proveedor no fue concluyente ({})",
                    compra.getId(), e.getClass().getSimpleName());
        }
    }

    private void cerrar(Compra compra, EstadoCompra estado, String codigo, RespuestaTransaccion respuesta) {
        compra.setEstado(estado);
        compra.setCodigoProveedor(codigo);
        if (respuesta != null) {
            compra.setRespuestaXml(respuesta.xml());
            if (estado == EstadoCompra.EXITOSA) {
                compra.setIdTx(respuesta.idTx());
                compra.setAutorizacion(respuesta.numAutorizacion());
            }
        }
        guardar(compra);
    }

    private Compra guardar(Compra compra) {
        compra.setFechaActualizacion(LocalDateTime.now(reloj));
        return compraRepository.saveAndFlush(compra);
    }

    private boolean esIncierta(String codigoProveedor) {
        return codigoProveedor != null
                && (codigoProveedor.startsWith(PREFIJO_HTTP_SERVIDOR) || CODIGO_XML_INVALIDO.equals(codigoProveedor));
    }

    private String generarUpc(Long id) {
        return "OB" + String.format("%010d", id);
    }

    private String normalizarLlave(String llave) {
        return llave.trim().toLowerCase();
    }
}

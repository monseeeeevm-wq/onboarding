package com.banco.onboarding.dto;

import com.banco.onboarding.entity.Compra;
import com.banco.onboarding.entity.EstadoCompra;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;

public record CompraResponse(
        Long id,
        String llave,
        EstadoCompra estado,
        String servicio,
        String producto,
        BigDecimal monto,
        String referencia,
        Long folio,
        String autorizacion,
        String codigoProveedor,
        Instant fecha,
        String mensaje
) {

    public static CompraResponse desde(Compra compra) {
        Instant fecha = compra.getFechaCreacion() == null
                ? null
                : compra.getFechaCreacion().toInstant(ZoneOffset.UTC);
        return new CompraResponse(compra.getId(), compra.getLlave(), compra.getEstado(), compra.getServicio(),
                compra.getProducto(), compra.getMonto(), compra.getReferencia(), compra.getIdTx(),
                compra.getAutorizacion(), compra.getCodigoProveedor(), fecha, mensajePara(compra.getEstado()));
    }

    private static String mensajePara(EstadoCompra estado) {
        return switch (estado) {
            case EXITOSA -> "La compra se realizó correctamente.";
            case RECHAZADA -> "El proveedor rechazó la compra. No se realizó ningún cargo.";
            case POR_CONCILIAR -> "La compra está pendiente de confirmación. No la repitas: se verificará con el proveedor.";
            case PENDIENTE -> "La compra se está procesando.";
        };
    }
}

package com.banco.onboarding.integration.gestopago;

import java.math.BigDecimal;

public record PagoGestopago(
        Integer idServicio,
        Integer idProducto,
        String telefono,
        String referencia,
        BigDecimal monto,
        String upc
) {
}

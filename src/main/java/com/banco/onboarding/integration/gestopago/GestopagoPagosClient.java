package com.banco.onboarding.integration.gestopago;

public interface GestopagoPagosClient {

    RespuestaTransaccion enviarPago(PagoGestopago pago);

    RespuestaTransaccion confirmarPago(PagoGestopago pago);
}

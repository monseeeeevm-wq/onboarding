package com.banco.onboarding.integration.gestopago;

public record RespuestaTransaccion(
        String codigo,
        String texto,
        Long idTx,
        String numAutorizacion,
        String xml
) {

    @Override
    public String toString() {
        return "RespuestaTransaccion[codigo=" + codigo + ", idTx=" + idTx + "]";
    }
}

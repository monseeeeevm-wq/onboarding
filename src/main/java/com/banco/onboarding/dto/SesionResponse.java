package com.banco.onboarding.dto;

import com.banco.onboarding.entity.Dispositivo;

import java.time.Instant;

public record SesionResponse(String token, Instant expira, Dispositivo dispositivo) {

    @Override
    public String toString() {
        return "SesionResponse[expira=" + expira + ", dispositivo=" + dispositivo + ", token=****]";
    }
}
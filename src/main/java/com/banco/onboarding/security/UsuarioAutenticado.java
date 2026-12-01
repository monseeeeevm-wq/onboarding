package com.banco.onboarding.security;

import java.util.UUID;

public record UsuarioAutenticado(Integer usuarioId, UUID sesionId) {
}
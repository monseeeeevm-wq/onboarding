package com.banco.onboarding.controller;

import com.banco.onboarding.dto.ApiResponse;
import com.banco.onboarding.dto.ConfiguracionDobleFactorRequest;
import com.banco.onboarding.dto.ConfiguracionDobleFactorResponse;
import com.banco.onboarding.dto.LoginRequest;
import com.banco.onboarding.dto.LoginResponse;
import com.banco.onboarding.dto.SesionResponse;
import com.banco.onboarding.dto.VerificacionDobleFactorRequest;
import com.banco.onboarding.security.UsuarioAutenticado;
import com.banco.onboarding.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService service;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> iniciarSesion(@Valid @RequestBody LoginRequest request) {
        LoginResponse respuesta = service.iniciarSesion(request);
        return ResponseEntity.ok(ApiResponse.ok(HttpStatus.OK, "Credenciales correctas, continúa con la verificación", respuesta));
    }

    @PostMapping("/2fa/configurar")
    public ResponseEntity<ApiResponse<ConfiguracionDobleFactorResponse>> configurar(
            @Valid @RequestBody ConfiguracionDobleFactorRequest request) {
        ConfiguracionDobleFactorResponse respuesta = service.configurarDobleFactor(request);
        return ResponseEntity.ok(ApiResponse.ok(HttpStatus.OK, "Registra este secreto en tu aplicación autenticadora", respuesta));
    }

    @PostMapping("/2fa/verificar")
    public ResponseEntity<ApiResponse<SesionResponse>> verificar(
            @Valid @RequestBody VerificacionDobleFactorRequest request) {
        SesionResponse respuesta = service.verificarDobleFactor(request);
        return ResponseEntity.ok(ApiResponse.ok(HttpStatus.OK, "Sesión iniciada correctamente", respuesta));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> cerrarSesion(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        service.cerrarSesion(usuario.sesionId());
        return ResponseEntity.ok(ApiResponse.<Void>ok(HttpStatus.OK, "Sesión cerrada correctamente", null));
    }
}
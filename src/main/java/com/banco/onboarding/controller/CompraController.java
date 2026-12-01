package com.banco.onboarding.controller;

import com.banco.onboarding.dto.ApiResponse;
import com.banco.onboarding.dto.CompraRequest;
import com.banco.onboarding.dto.CompraResponse;
import com.banco.onboarding.dto.ConciliarRequest;
import com.banco.onboarding.dto.HistorialRequest;
import com.banco.onboarding.dto.PaginaResponse;
import com.banco.onboarding.security.UsuarioAutenticado;
import com.banco.onboarding.service.CompraService;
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
@RequestMapping("/compras")
@RequiredArgsConstructor
public class CompraController {

    private final CompraService service;

    @PostMapping
    public ResponseEntity<ApiResponse<CompraResponse>> comprar(
            @AuthenticationPrincipal UsuarioAutenticado usuario,
            @Valid @RequestBody CompraRequest request) {
        return responder(service.comprar(usuario.usuarioId(), request));
    }

    @PostMapping("/conciliar")
    public ResponseEntity<ApiResponse<CompraResponse>> conciliar(
            @AuthenticationPrincipal UsuarioAutenticado usuario,
            @Valid @RequestBody ConciliarRequest request) {
        return responder(service.conciliar(usuario.usuarioId(), request));
    }

    @PostMapping("/historial")
    public ResponseEntity<ApiResponse<PaginaResponse<CompraResponse>>> historial(
            @AuthenticationPrincipal UsuarioAutenticado usuario,
            @Valid @RequestBody HistorialRequest request) {
        PaginaResponse<CompraResponse> pagina = service.historial(usuario.usuarioId(), request);
        return ResponseEntity.ok(ApiResponse.ok(HttpStatus.OK, "Historial de compras exitosas", pagina));
    }

    private ResponseEntity<ApiResponse<CompraResponse>> responder(CompraResponse compra) {
        HttpStatus estado = switch (compra.estado()) {
            case EXITOSA -> HttpStatus.CREATED;
            case RECHAZADA -> HttpStatus.OK;
            case POR_CONCILIAR, PENDIENTE -> HttpStatus.ACCEPTED;
        };
        return ResponseEntity.status(estado).body(ApiResponse.ok(estado, compra.mensaje(), compra));
    }
}

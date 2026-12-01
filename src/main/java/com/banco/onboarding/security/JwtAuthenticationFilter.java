package com.banco.onboarding.security;

import com.banco.onboarding.entity.EstadoSesion;
import com.banco.onboarding.exception.TokenInvalidoException;
import com.banco.onboarding.repository.SesionRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String PREFIJO = "Bearer ";

    private final JwtService jwtService;
    private final SesionRepository sesionRepository;
    private final Clock reloj;

    public JwtAuthenticationFilter(JwtService jwtService, SesionRepository sesionRepository, Clock reloj) {
        this.jwtService = jwtService;
        this.sesionRepository = sesionRepository;
        this.reloj = reloj;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain cadena) throws ServletException, IOException {
        String encabezado = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (encabezado != null && encabezado.startsWith(PREFIJO)) {
            autenticar(encabezado.substring(PREFIJO.length()).trim());
        }
        cadena.doFilter(request, response);
    }

    private void autenticar(String token) {
        try {
            JwtService.SesionJwt sesion = jwtService.validarSesion(token);
            boolean activa = sesionRepository.existsByIdAndEstadoAndFechaExpiracionAfter(
                    sesion.sesionId(), EstadoSesion.ACTIVA, LocalDateTime.now(reloj));
            if (activa) {
                UsuarioAutenticado principal = new UsuarioAutenticado(sesion.usuarioId(), sesion.sesionId());
                SecurityContextHolder.getContext()
                        .setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
            }
        } catch (TokenInvalidoException e) {
            SecurityContextHolder.clearContext();
        }
    }
}
package com.banco.onboarding.config;

import com.banco.onboarding.repository.SesionRepository;
import com.banco.onboarding.security.JwtAuthenticationFilter;
import com.banco.onboarding.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService,
                                           SesionRepository sesionRepository, Clock reloj) throws Exception {
        JwtAuthenticationFilter filtroJwt = new JwtAuthenticationFilter(jwtService, sesionRepository, reloj);
        http.csrf(csrf -> csrf.disable())
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/auth/login", "/auth/2fa/configurar", "/auth/2fa/verificar").permitAll()
                    .requestMatchers("/auth/**", "/productos/**").authenticated()
                    .anyRequest().permitAll())
            .exceptionHandling(errores -> errores.authenticationEntryPoint(SecurityConfig::responderNoAutorizado))
            .addFilterBefore(filtroJwt, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void responderNoAutorizado(HttpServletRequest request, HttpServletResponse response,
                                              AuthenticationException ex) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"exito\":false,\"estado\":401,\"mensaje\":\"No autorizado\","
                + "\"datos\":null,\"errores\":[\"Inicia sesión para continuar\"],\"fecha\":\""
                + LocalDateTime.now() + "\"}");
    }
}
package com.banco.onboarding.service;

import com.banco.onboarding.dto.ConfiguracionDobleFactorRequest;
import com.banco.onboarding.dto.ConfiguracionDobleFactorResponse;
import com.banco.onboarding.dto.LoginRequest;
import com.banco.onboarding.dto.LoginResponse;
import com.banco.onboarding.dto.PasoAutenticacion;
import com.banco.onboarding.dto.SesionResponse;
import com.banco.onboarding.dto.VerificacionDobleFactorRequest;
import com.banco.onboarding.entity.Dispositivo;
import com.banco.onboarding.entity.EstadoSesion;
import com.banco.onboarding.entity.Sesion;
import com.banco.onboarding.entity.Usuario;
import com.banco.onboarding.entity.UsuarioDobleFactor;
import com.banco.onboarding.exception.CodigoDobleFactorInvalidoException;
import com.banco.onboarding.exception.CredencialesInvalidasException;
import com.banco.onboarding.exception.ReglaNegocioException;
import com.banco.onboarding.exception.SesionActivaException;
import com.banco.onboarding.exception.TokenInvalidoException;
import com.banco.onboarding.repository.SesionRepository;
import com.banco.onboarding.repository.UsuarioDobleFactorRepository;
import com.banco.onboarding.repository.UsuarioRepository;
import com.banco.onboarding.security.JwtService;
import com.banco.onboarding.security.TotpService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.OptionalLong;
import java.util.UUID;

@Slf4j
@Service
public class AuthService {

    private static final String EMISOR = "Onboarding Banco";

    private final UsuarioRepository usuarioRepository;
    private final UsuarioDobleFactorRepository dobleFactorRepository;
    private final SesionRepository sesionRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TotpService totpService;
    private final Clock reloj;
    private final String hashFicticio;

    public AuthService(UsuarioRepository usuarioRepository,
                       UsuarioDobleFactorRepository dobleFactorRepository,
                       SesionRepository sesionRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       TotpService totpService,
                       Clock reloj) {
        this.usuarioRepository = usuarioRepository;
        this.dobleFactorRepository = dobleFactorRepository;
        this.sesionRepository = sesionRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.totpService = totpService;
        this.reloj = reloj;
        this.hashFicticio = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public LoginResponse iniciarSesion(LoginRequest request) {
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(request.correo().trim()).orElse(null);
        String hash = usuario != null ? usuario.getPassword() : hashFicticio;
        boolean coincide = passwordEncoder.matches(request.password(), hash);
        if (usuario == null || !coincide || !Boolean.TRUE.equals(usuario.getActivo())) {
            log.warn("Intento de inicio de sesión fallido");
            throw new CredencialesInvalidasException();
        }
        boolean configurado = dobleFactorRepository.findById(usuario.getId())
                .map(UsuarioDobleFactor::getActivo)
                .orElse(false);
        String token = jwtService.emitirDesafio(usuario.getId(), request.dispositivo());
        PasoAutenticacion paso = configurado ? PasoAutenticacion.VERIFICAR_2FA : PasoAutenticacion.CONFIGURAR_2FA;
        return new LoginResponse(token, paso);
    }

    @Transactional
    public ConfiguracionDobleFactorResponse configurarDobleFactor(ConfiguracionDobleFactorRequest request) {
        JwtService.DesafioJwt desafio = jwtService.validarDesafio(request.tokenTemporal());
        Usuario usuario = buscarUsuarioActivo(desafio.usuarioId());
        UsuarioDobleFactor registro = dobleFactorRepository.findById(usuario.getId())
                .orElseGet(UsuarioDobleFactor::new);
        if (Boolean.TRUE.equals(registro.getActivo())) {
            throw new ReglaNegocioException("El doble factor ya está configurado para este usuario");
        }
        registro.setUsuarioId(usuario.getId());
        registro.setSecreto(totpService.generarSecreto());
        registro.setActivo(false);
        registro.setUltimoContador(0L);
        dobleFactorRepository.save(registro);
        String uri = totpService.construirUri(EMISOR, usuario.getCorreo(), registro.getSecreto());
        return new ConfiguracionDobleFactorResponse(registro.getSecreto(), uri);
    }

    @Transactional
    public SesionResponse verificarDobleFactor(VerificacionDobleFactorRequest request) {
        JwtService.DesafioJwt desafio = jwtService.validarDesafio(request.tokenTemporal());
        Usuario usuario = buscarUsuarioActivo(desafio.usuarioId());
        UsuarioDobleFactor dobleFactor = dobleFactorRepository.findById(usuario.getId())
                .orElseThrow(() -> new ReglaNegocioException("Primero debes configurar el doble factor de autenticación"));

        confirmarCodigo(dobleFactor, request.codigo());

        LocalDateTime ahora = LocalDateTime.now(reloj);
        cerrarSesionAnterior(usuario.getId(), request.cerrarSesionAnterior(), ahora);
        return crearSesion(usuario.getId(), desafio.dispositivo(), ahora);
    }

    @Transactional
    public void cerrarSesion(UUID sesionId) {
        sesionRepository.findById(sesionId)
                .filter(sesion -> sesion.getEstado() == EstadoSesion.ACTIVA)
                .ifPresent(sesion -> {
                    sesion.setEstado(EstadoSesion.CERRADA);
                    sesion.setFechaCierre(LocalDateTime.now(reloj));
                    log.info("Sesión cerrada en dispositivo {}", sesion.getDispositivo());
                });
    }

    private Usuario buscarUsuarioActivo(Integer usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .filter(usuario -> Boolean.TRUE.equals(usuario.getActivo()))
                .orElseThrow(TokenInvalidoException::new);
    }

    private void confirmarCodigo(UsuarioDobleFactor dobleFactor, String codigo) {
        OptionalLong contador = totpService.contadorCoincidente(dobleFactor.getSecreto(), codigo);
        if (contador.isEmpty() || contador.getAsLong() <= dobleFactor.getUltimoContador()) {
            log.warn("Código de doble factor rechazado");
            throw new CodigoDobleFactorInvalidoException();
        }
        dobleFactor.setUltimoContador(contador.getAsLong());
        if (!Boolean.TRUE.equals(dobleFactor.getActivo())) {
            dobleFactor.setActivo(true);
            dobleFactor.setFechaActivacion(LocalDateTime.now(reloj));
        }
        dobleFactorRepository.save(dobleFactor);
    }

    private void cerrarSesionAnterior(Integer usuarioId, boolean permitirCierre, LocalDateTime ahora) {
        sesionRepository.findByUsuarioIdAndEstado(usuarioId, EstadoSesion.ACTIVA).ifPresent(anterior -> {
            boolean vigente = anterior.getFechaExpiracion().isAfter(ahora);
            if (vigente && !permitirCierre) {
                throw new SesionActivaException(anterior.getDispositivo());
            }
            anterior.setEstado(vigente ? EstadoSesion.REEMPLAZADA : EstadoSesion.EXPIRADA);
            anterior.setFechaCierre(ahora);
            sesionRepository.saveAndFlush(anterior);
        });
    }

    private SesionResponse crearSesion(Integer usuarioId, Dispositivo dispositivo, LocalDateTime ahora) {
        Instant expira = jwtService.calcularExpiracionSesion();
        Sesion sesion = new Sesion();
        sesion.setId(UUID.randomUUID());
        sesion.setUsuarioId(usuarioId);
        sesion.setDispositivo(dispositivo);
        sesion.setEstado(EstadoSesion.ACTIVA);
        sesion.setFechaCreacion(ahora);
        sesion.setFechaExpiracion(LocalDateTime.ofInstant(expira, ZoneOffset.UTC));
        try {
            sesionRepository.saveAndFlush(sesion);
        } catch (DataIntegrityViolationException e) {
            throw new SesionActivaException(null);
        }
        log.info("Sesión iniciada en dispositivo {}", dispositivo);
        return new SesionResponse(jwtService.emitirSesion(sesion.getId(), usuarioId, expira), expira, dispositivo);
    }
}
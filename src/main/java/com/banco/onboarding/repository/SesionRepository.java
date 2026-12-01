package com.banco.onboarding.repository;

import com.banco.onboarding.entity.EstadoSesion;
import com.banco.onboarding.entity.Sesion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface SesionRepository extends JpaRepository<Sesion, UUID> {

    Optional<Sesion> findByUsuarioIdAndEstado(Integer usuarioId, EstadoSesion estado);

    boolean existsByIdAndEstadoAndFechaExpiracionAfter(UUID id, EstadoSesion estado, LocalDateTime ahora);
}
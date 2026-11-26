package com.banco.onboarding.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "usuario_2fa")
@Getter
@Setter
@NoArgsConstructor
public class UsuarioDobleFactor {

    @Id
    @Column(name = "usuario_id")
    private Integer usuarioId;

    @Column(nullable = false, length = 64)
    private String secreto;

    @Column(nullable = false)
    private Boolean activo = false;

    @Column(name = "ultimo_contador", nullable = false)
    private Long ultimoContador = 0L;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_activacion")
    private LocalDateTime fechaActivacion;

    @PrePersist
    void alCrear() {
        this.fechaCreacion = LocalDateTime.now();
    }
}
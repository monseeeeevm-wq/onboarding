package com.banco.onboarding.repository;

import com.banco.onboarding.entity.Compra;
import com.banco.onboarding.entity.EstadoCompra;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    Optional<Compra> findByUsuarioIdAndLlave(Integer usuarioId, String llave);

    Page<Compra> findByUsuarioIdAndEstado(Integer usuarioId, EstadoCompra estado, Pageable pageable);
}

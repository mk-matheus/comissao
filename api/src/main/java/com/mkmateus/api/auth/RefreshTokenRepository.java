package com.mkmateus.api.auth;

import com.mkmateus.api.common.jpa.RecursoUsuarioRepository;

import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends RecursoUsuarioRepository<RefreshToken> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("update RefreshToken r set r.revogadoEm = :agora where r.familiaId = :familia and r.revogadoEm is null")
    int revogarFamilia(@Param("familia") UUID familia, @Param("agora") Instant agora);

    @Modifying
    @Query("update RefreshToken r set r.revogadoEm = :agora where r.usuario.id = :usuario and r.revogadoEm is null")
    int revogarUsuario(@Param("usuario") UUID usuario, @Param("agora") Instant agora);
}

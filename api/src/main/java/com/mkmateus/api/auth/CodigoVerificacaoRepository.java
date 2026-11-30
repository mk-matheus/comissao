package com.mkmateus.api.auth;

import com.mkmateus.api.common.jpa.RecursoUsuarioRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CodigoVerificacaoRepository extends RecursoUsuarioRepository<CodigoVerificacao> {
    Optional<CodigoVerificacao> findFirstByUsuarioIdAndTipoAndUsadoEmIsNullOrderByCriadoEmDesc(UUID usuarioId, TipoCodigoVerificacao tipo);
    long deleteByExpiraEmBefore(java.time.Instant limite);
    long countByUsuarioIdAndTipoAndCriadoEmAfter(UUID usuarioId, TipoCodigoVerificacao tipo, java.time.Instant desde);
    @Modifying
    @Query("update CodigoVerificacao c set c.usadoEm = :agora where c.usuario.id = :usuarioId and c.tipo = :tipo and c.usadoEm is null")
    int invalidarAtivos(@Param("usuarioId") UUID usuarioId, @Param("tipo") TipoCodigoVerificacao tipo, @Param("agora") java.time.Instant agora);
}

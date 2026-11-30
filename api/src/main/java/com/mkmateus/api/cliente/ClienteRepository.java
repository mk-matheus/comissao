package com.mkmateus.api.cliente;

import com.mkmateus.api.common.jpa.RecursoUsuarioRepository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClienteRepository extends RecursoUsuarioRepository<Cliente> {

    Optional<Cliente> findByUsuarioIdAndNomeNormalizado(UUID usuarioId, String nomeNormalizado);

    @Query("select c from Cliente c where c.usuario.id = :usuarioId and (:ativo is null or c.ativo = :ativo) and (:busca = '' or c.nomeNormalizado like concat('%', :busca, '%'))")
    Page<Cliente> listar(@Param("usuarioId") UUID usuarioId, @Param("ativo") Boolean ativo, @Param("busca") String busca, Pageable pageable);

    Optional<Cliente> findByIdAndUsuarioId(UUID id, UUID usuarioId);
}

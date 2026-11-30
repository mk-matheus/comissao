package com.mkmateus.api.servico;

import com.mkmateus.api.common.jpa.RecursoUsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.UUID;

public interface ServicoRepository extends RecursoUsuarioRepository<Servico> {
    @Query("select s from Servico s where s.usuario.id = :usuarioId and (:ativo is null or s.ativo = :ativo) and (:busca = '' or lower(s.nome) like lower(concat('%', :busca, '%'))) ")
    Page<Servico> listar(@Param("usuarioId") UUID usuarioId, @Param("ativo") Boolean ativo, @Param("busca") String busca, Pageable pageable);
    Optional<Servico> findByIdAndUsuarioId(java.util.UUID id, java.util.UUID usuarioId);
}

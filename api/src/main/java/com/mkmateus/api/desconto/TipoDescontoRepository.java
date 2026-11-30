package com.mkmateus.api.desconto;

import com.mkmateus.api.common.jpa.RecursoUsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.UUID;

public interface TipoDescontoRepository extends RecursoUsuarioRepository<TipoDesconto> {
    @Query("select t from TipoDesconto t where t.usuario.id = :usuarioId and (:ativo is null or t.ativo = :ativo) and (:busca = '' or lower(t.nome) like lower(concat('%', :busca, '%'))) ")
    Page<TipoDesconto> listar(@Param("usuarioId") UUID usuarioId, @Param("ativo") Boolean ativo, @Param("busca") String busca, Pageable pageable);
    Optional<TipoDesconto> findByIdAndUsuarioId(UUID id, UUID usuarioId);
}

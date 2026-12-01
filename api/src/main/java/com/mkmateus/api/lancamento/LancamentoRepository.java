package com.mkmateus.api.lancamento;

import com.mkmateus.api.common.jpa.RecursoUsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.List;
import java.math.BigDecimal;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

public interface LancamentoRepository extends RecursoUsuarioRepository<Lancamento> {
    Optional<Lancamento> findByIdAndUsuarioIdAndExcluidoEmIsNull(UUID id, UUID usuarioId);

    @Query("""
            select l from Lancamento l
            where l.usuario.id = :usuarioId and l.excluidoEm is null
              and (:de is null or l.data >= :de)
              and (:ate is null or l.data <= :ate)
              and (:cicloId is null or l.ciclo.id = :cicloId)
              and (:servicoId is null or l.servico.id = :servicoId)
              and (:clienteId is null or l.cliente.id = :clienteId)
            """)
    Page<Lancamento> listar(@Param("usuarioId") UUID usuarioId,
                            @Param("de") LocalDate de,
                            @Param("ate") LocalDate ate,
                            @Param("cicloId") UUID cicloId,
                            @Param("servicoId") UUID servicoId,
                            @Param("clienteId") UUID clienteId,
                            Pageable pageable);

    @Query("""
            select count(l), coalesce(sum(l.valorBruto), 0), coalesce(sum(l.valorComissao), 0)
            from Lancamento l
            where l.usuario.id = :usuarioId and l.excluidoEm is null
              and (:de is null or l.data >= :de)
              and (:ate is null or l.data <= :ate)
              and (:cicloId is null or l.ciclo.id = :cicloId)
              and (:servicoId is null or l.servico.id = :servicoId)
              and (:clienteId is null or l.cliente.id = :clienteId)
            """)
    Object[] resumo(@Param("usuarioId") UUID usuarioId,
                    @Param("de") LocalDate de,
                    @Param("ate") LocalDate ate,
                    @Param("cicloId") UUID cicloId,
                    @Param("servicoId") UUID servicoId,
                    @Param("clienteId") UUID clienteId);

    @Query("""
            select count(l), coalesce(sum(l.valorComissao), 0),
                   coalesce(min(l.data), :hoje), coalesce(max(l.data), :hoje)
            from Lancamento l
            where l.usuario.id = :usuarioId and l.cliente.id = :clienteId and l.excluidoEm is null
            """)
    Object[] resumoCliente(@Param("usuarioId") UUID usuarioId,
                           @Param("clienteId") UUID clienteId,
                           @Param("hoje") LocalDate hoje);

    @Query("""
            select count(l) from Lancamento l
            where l.usuario.id = :usuarioId and l.excluidoEm is null
              and (:de is null or l.data >= :de) and (:ate is null or l.data <= :ate)
              and (:cicloId is null or l.ciclo.id = :cicloId)
              and (:servicoId is null or l.servico.id = :servicoId)
              and (:clienteId is null or l.cliente.id = :clienteId)
            """)
    long contarResumo(@Param("usuarioId") UUID usuarioId, @Param("de") LocalDate de,
                      @Param("ate") LocalDate ate, @Param("cicloId") UUID cicloId,
                      @Param("servicoId") UUID servicoId, @Param("clienteId") UUID clienteId);

    @Query("""
            select coalesce(sum(l.valorBruto), 0) from Lancamento l
            where l.usuario.id = :usuarioId and l.excluidoEm is null
              and (:de is null or l.data >= :de) and (:ate is null or l.data <= :ate)
              and (:cicloId is null or l.ciclo.id = :cicloId)
              and (:servicoId is null or l.servico.id = :servicoId)
              and (:clienteId is null or l.cliente.id = :clienteId)
            """)
    BigDecimal somarBrutoResumo(@Param("usuarioId") UUID usuarioId, @Param("de") LocalDate de,
                                @Param("ate") LocalDate ate, @Param("cicloId") UUID cicloId,
                                @Param("servicoId") UUID servicoId, @Param("clienteId") UUID clienteId);

    @Query("""
            select coalesce(sum(l.valorComissao), 0) from Lancamento l
            where l.usuario.id = :usuarioId and l.excluidoEm is null
              and (:de is null or l.data >= :de) and (:ate is null or l.data <= :ate)
              and (:cicloId is null or l.ciclo.id = :cicloId)
              and (:servicoId is null or l.servico.id = :servicoId)
              and (:clienteId is null or l.cliente.id = :clienteId)
            """)
    BigDecimal somarComissaoResumo(@Param("usuarioId") UUID usuarioId, @Param("de") LocalDate de,
                                   @Param("ate") LocalDate ate, @Param("cicloId") UUID cicloId,
                                   @Param("servicoId") UUID servicoId, @Param("clienteId") UUID clienteId);

    @Query("select count(l) from Lancamento l where l.usuario.id = :usuarioId and l.cliente.id = :clienteId and l.excluidoEm is null")
    long contarCliente(@Param("usuarioId") UUID usuarioId, @Param("clienteId") UUID clienteId);

    @Query("select coalesce(sum(l.valorComissao), 0) from Lancamento l where l.usuario.id = :usuarioId and l.cliente.id = :clienteId and l.excluidoEm is null")
    BigDecimal somarComissaoCliente(@Param("usuarioId") UUID usuarioId, @Param("clienteId") UUID clienteId);

    @Query("select min(l.data) from Lancamento l where l.usuario.id = :usuarioId and l.cliente.id = :clienteId and l.excluidoEm is null")
    LocalDate primeiraVisitaCliente(@Param("usuarioId") UUID usuarioId, @Param("clienteId") UUID clienteId);

    @Query("select max(l.data) from Lancamento l where l.usuario.id = :usuarioId and l.cliente.id = :clienteId and l.excluidoEm is null")
    LocalDate ultimaVisitaCliente(@Param("usuarioId") UUID usuarioId, @Param("clienteId") UUID clienteId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select l from Lancamento l
            where l.usuario.id = :usuarioId and l.ciclo.id = :cicloId and l.excluidoEm is null
            """)
    List<Lancamento> bloquearAtivosPorCiclo(@Param("usuarioId") UUID usuarioId,
                                             @Param("cicloId") UUID cicloId);
}

package com.mkmateus.api.desconto;

import com.mkmateus.api.common.jpa.RecursoUsuarioRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;
import java.math.BigDecimal;

public interface DescontoRepository extends RecursoUsuarioRepository<Desconto> {
    @Query("""
            select d from Desconto d
            where d.usuario.id = :usuarioId and d.lancamento.id in :lancamentoIds
            """)
    List<Desconto> findLancamentoIds(@Param("usuarioId") UUID usuarioId,
                                    @Param("lancamentoIds") List<UUID> lancamentoIds);

    @Query("select d from Desconto d where d.usuario.id = :usuarioId and d.lancamento.id = :lancamentoId")
    List<Desconto> findByLancamento(@Param("usuarioId") UUID usuarioId,
                                    @Param("lancamentoId") UUID lancamentoId);

    @Modifying
    @Query("delete from Desconto d where d.usuario.id = :usuarioId and d.lancamento.id = :lancamentoId")
    void deleteByLancamento(@Param("usuarioId") UUID usuarioId,
                            @Param("lancamentoId") UUID lancamentoId);

    @Query("select d from Desconto d where d.usuario.id = :usuarioId and d.ciclo.id = :cicloId")
    List<Desconto> findByCiclo(@Param("usuarioId") UUID usuarioId,
                                @Param("cicloId") UUID cicloId);

    @Modifying
    @Query("delete from Desconto d where d.usuario.id = :usuarioId and d.ciclo.id = :cicloId")
    void deleteByCiclo(@Param("usuarioId") UUID usuarioId,
                       @Param("cicloId") UUID cicloId);

    @Query("""
            select coalesce(sum(d.valorCalculado), 0) from Desconto d
            where d.usuario.id = :usuarioId
              and d.lancamento is not null
              and d.lancamento.excluidoEm is null
              and (:de is null or d.lancamento.data >= :de)
              and (:ate is null or d.lancamento.data <= :ate)
              and (:cicloId is null or d.lancamento.ciclo.id = :cicloId)
              and (:servicoId is null or d.lancamento.servico.id = :servicoId)
              and (:clienteId is null or d.lancamento.cliente.id = :clienteId)
            """)
    BigDecimal somarLancamentos(@Param("usuarioId") UUID usuarioId,
                                @Param("de") java.time.LocalDate de,
                                @Param("ate") java.time.LocalDate ate,
                                @Param("cicloId") UUID cicloId,
                                @Param("servicoId") UUID servicoId,
                                @Param("clienteId") UUID clienteId);
}

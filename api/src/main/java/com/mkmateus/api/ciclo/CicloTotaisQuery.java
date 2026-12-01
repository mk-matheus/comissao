package com.mkmateus.api.ciclo;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Totais de ciclos calculados na hora a partir dos lançamentos não excluídos.
 * Duas consultas agregadas por chamada, independentemente de quantos ciclos forem pedidos (sem N+1).
 */
@Component
public class CicloTotaisQuery {

    /** Totais de um ciclo; {@code descontosLancamentos} não inclui descontos do ciclo. */
    public record Totais(long quantidade, BigDecimal bruto, BigDecimal comissao, BigDecimal descontosLancamentos) {

        static final Totais ZERO = new Totais(0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    private final EntityManager em;

    public CicloTotaisQuery(EntityManager em) {
        this.em = em;
    }

    public Map<UUID, Totais> calcular(UUID usuarioId, Collection<UUID> cicloIds) {
        Map<UUID, Totais> resultado = new HashMap<>();
        if (cicloIds.isEmpty()) {
            return resultado;
        }
        Map<UUID, BigDecimal> descontos = new HashMap<>();
        for (Object[] linha : descontosPorCiclo(usuarioId, cicloIds)) {
            descontos.put((UUID) linha[0], decimal(linha[1]));
        }
        for (Object[] linha : lancamentosPorCiclo(usuarioId, cicloIds)) {
            UUID cicloId = (UUID) linha[0];
            resultado.put(cicloId, new Totais(((Number) linha[1]).longValue(), decimal(linha[2]), decimal(linha[3]),
                    descontos.getOrDefault(cicloId, BigDecimal.ZERO)));
        }
        for (UUID id : cicloIds) {
            resultado.putIfAbsent(id, Totais.ZERO);
        }
        return resultado;
    }

    private static BigDecimal decimal(Object valor) {
        return valor instanceof BigDecimal b ? b : new BigDecimal(valor.toString());
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> lancamentosPorCiclo(UUID usuarioId, Collection<UUID> cicloIds) {
        return em.createQuery("""
                        select l.ciclo.id, count(l), coalesce(sum(l.valorBruto), 0), coalesce(sum(l.valorComissao), 0)
                        from Lancamento l
                        where l.usuario.id = :usuarioId and l.ciclo.id in :ids and l.excluidoEm is null
                        group by l.ciclo.id
                        """)
                .setParameter("usuarioId", usuarioId)
                .setParameter("ids", cicloIds)
                .getResultList();
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> descontosPorCiclo(UUID usuarioId, Collection<UUID> cicloIds) {
        return em.createQuery("""
                        select l.ciclo.id, coalesce(sum(d.valorCalculado), 0)
                        from Desconto d join d.lancamento l
                        where d.usuario.id = :usuarioId and l.ciclo.id in :ids and l.excluidoEm is null
                        group by l.ciclo.id
                        """)
                .setParameter("usuarioId", usuarioId)
                .setParameter("ids", cicloIds)
                .getResultList();
    }
}

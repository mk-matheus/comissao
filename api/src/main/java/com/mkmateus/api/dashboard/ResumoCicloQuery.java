package com.mkmateus.api.dashboard;

import com.mkmateus.api.ciclo.Ciclo;
import com.mkmateus.api.ciclo.StatusCiclo;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Component
public class ResumoCicloQuery {
    private final EntityManager em;

    public ResumoCicloQuery(EntityManager em) {
        this.em = em;
    }

    public record PeriodoResumo(UUID id, LocalDate inicio, LocalDate fim, StatusCiclo status,
                                long quantidade, BigDecimal bruto, BigDecimal comissao,
                                BigDecimal descontos, BigDecimal liquido) {
    }

    public PeriodoResumo calcular(UUID usuarioId, LocalDate inicio, LocalDate fim) {
        @SuppressWarnings("unchecked")
        List<Ciclo> fechados = em.createQuery("""
                        select c from Ciclo c
                        where c.usuario.id = :usuarioId and c.status = :fechado
                          and c.dataInicio <= :fim and c.dataFim >= :inicio
                        order by c.dataInicio desc
                        """)
                .setParameter("usuarioId", usuarioId)
                .setParameter("fechado", StatusCiclo.FECHADO)
                .setParameter("inicio", inicio)
                .setParameter("fim", fim)
                .setMaxResults(1)
                .getResultList();

        if (!fechados.isEmpty()) {
            Ciclo c = fechados.get(0);
            long quantidade = em.createQuery("""
                            select count(l) from Lancamento l
                            where l.usuario.id = :usuarioId and l.ciclo.id = :cicloId
                              and l.excluidoEm is null
                            """, Long.class)
                    .setParameter("usuarioId", usuarioId)
                    .setParameter("cicloId", c.getId())
                    .getSingleResult();
            return new PeriodoResumo(c.getId(), c.getDataInicio(), c.getDataFim(), c.getStatus(),
                    quantidade, decimal(c.getTotalBruto()), decimal(c.getTotalComissao()),
                    decimal(c.getTotalDescontosLancamentos()).add(decimal(c.getTotalDescontosCiclo())),
                    decimal(c.getTotalLiquido()));
        }

        @SuppressWarnings("unchecked")
        List<Ciclo> existentes = em.createQuery("""
                        select c from Ciclo c
                        where c.usuario.id = :usuarioId
                          and c.dataInicio <= :fim and c.dataFim >= :inicio
                        order by c.dataInicio desc
                        """)
                .setParameter("usuarioId", usuarioId)
                .setParameter("inicio", inicio)
                .setParameter("fim", fim)
                .setMaxResults(1)
                .getResultList();

        Object[] agregados = (Object[]) em.createQuery("""
                        select count(l), coalesce(sum(l.valorBruto), 0), coalesce(sum(l.valorComissao), 0)
                        from Lancamento l
                        where l.usuario.id = :usuarioId and l.excluidoEm is null
                          and l.data >= :inicio and l.data <= :fim
                        """)
                .setParameter("usuarioId", usuarioId)
                .setParameter("inicio", inicio)
                .setParameter("fim", fim)
                .getSingleResult();

        long quantidade = ((Number) agregados[0]).longValue();
        BigDecimal bruto = decimal(agregados[1]);
        BigDecimal comissao = decimal(agregados[2]);
        BigDecimal descontos = lancamentoDescontos(usuarioId, inicio, fim);
        UUID id = existentes.isEmpty() ? null : existentes.get(0).getId();
        StatusCiclo status = existentes.isEmpty() ? StatusCiclo.ABERTO : existentes.get(0).getStatus();
        return new PeriodoResumo(id, inicio, fim, status, quantidade, bruto, comissao,
                descontos, comissao.subtract(descontos));
    }

    private BigDecimal lancamentoDescontos(UUID usuarioId, LocalDate inicio, LocalDate fim) {
        Object resultado = em.createQuery("""
                        select coalesce(sum(d.valorCalculado), 0)
                        from Desconto d join d.lancamento l
                        where d.usuario.id = :usuarioId and l.excluidoEm is null
                          and l.data >= :inicio and l.data <= :fim
                        """)
                .setParameter("usuarioId", usuarioId)
                .setParameter("inicio", inicio)
                .setParameter("fim", fim)
                .getSingleResult();
        return decimal(resultado);
    }

    public record Identificado(UUID id, String nome, BigDecimal comissao) {
    }

    public Identificado servicoMaisRentavel(UUID usuarioId, LocalDate inicio, LocalDate fim) {
        @SuppressWarnings("unchecked")
        List<Object[]> linhas = em.createQuery("""
                        select l.servico.id, l.servico.nome, coalesce(sum(l.valorComissao), 0)
                        from Lancamento l
                        where l.usuario.id = :usuarioId and l.excluidoEm is null
                          and l.data >= :inicio and l.data <= :fim
                        group by l.servico.id, l.servico.nome
                        order by sum(l.valorComissao) desc, l.servico.nome asc
                        """)
                .setParameter("usuarioId", usuarioId)
                .setParameter("inicio", inicio)
                .setParameter("fim", fim)
                .setMaxResults(1)
                .getResultList();
        return linhas.isEmpty() ? null
                : new Identificado((UUID) linhas.get(0)[0], (String) linhas.get(0)[1],
                        decimal(linhas.get(0)[2]));
    }

    public Identificado clienteTop(UUID usuarioId) {
        @SuppressWarnings("unchecked")
        List<Object[]> linhas = em.createQuery("""
                        select l.cliente.id, l.cliente.nome, coalesce(sum(l.valorComissao), 0)
                        from Lancamento l
                        where l.usuario.id = :usuarioId and l.excluidoEm is null
                        group by l.cliente.id, l.cliente.nome
                        order by sum(l.valorComissao) desc, l.cliente.nome asc
                        """)
                .setParameter("usuarioId", usuarioId)
                .setMaxResults(1)
                .getResultList();
        return linhas.isEmpty() ? null
                : new Identificado((UUID) linhas.get(0)[0], (String) linhas.get(0)[1],
                        decimal(linhas.get(0)[2]));
    }

    public long contarLancamentos(UUID usuarioId) {
        return em.createQuery("""
                        select count(l) from Lancamento l
                        where l.usuario.id = :usuarioId and l.excluidoEm is null
                        """, Long.class)
                .setParameter("usuarioId", usuarioId)
                .getSingleResult();
    }

    public BigDecimal somarComissoes(UUID usuarioId) {
        return decimal(em.createQuery("""
                        select coalesce(sum(l.valorComissao), 0) from Lancamento l
                        where l.usuario.id = :usuarioId and l.excluidoEm is null
                        """, Object.class)
                .setParameter("usuarioId", usuarioId)
                .getSingleResult());
    }

    public long contarClientesAtivos(UUID usuarioId) {
        return em.createQuery("""
                        select count(c) from Cliente c
                        where c.usuario.id = :usuarioId and c.ativo = true
                        """, Long.class)
                .setParameter("usuarioId", usuarioId)
                .getSingleResult();
    }

    public long contarCiclosFechados(UUID usuarioId) {
        return em.createQuery("""
                        select count(c) from Ciclo c
                        where c.usuario.id = :usuarioId and c.status = :fechado
                        """, Long.class)
                .setParameter("usuarioId", usuarioId)
                .setParameter("fechado", StatusCiclo.FECHADO)
                .getSingleResult();
    }

    private static BigDecimal decimal(Object valor) {
        if (valor == null) {
            return BigDecimal.ZERO;
        }
        return valor instanceof BigDecimal b ? b : new BigDecimal(valor.toString());
    }
}

package com.mkmateus.api.ciclo;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class CicloDtos {

    private CicloDtos() {
    }

    public record ConfigRequest(@NotNull TipoCiclo tipo,
                                @NotNull ContagemCiclo contagem,
                                LocalDate dataInicial) {
    }

    public record ConfigItem(TipoCiclo tipo, ContagemCiclo contagem, LocalDate dataInicial, LocalDate vigenteAPartirDe) {
    }

    /** {@code pendente} é a troca já agendada para o próximo ciclo, quando existe. */
    public record ConfigResposta(ConfigItem vigente, ConfigItem pendente) {
    }

    public record PeriodoItem(LocalDate inicio, LocalDate fim) {
    }

    /** Hoje e os dois ciclos seguintes, já considerando quando a nova regra passa a valer. */
    public record Previa(LocalDate vigenteAPartirDe, List<PeriodoItem> ciclos) {
    }

    /**
     * Valores monetários como texto com 2 casas ({@code "40.00"}), como no restante da API.
     * Em ciclo aberto os totais são calculados na hora e {@code totalDescontosCiclo} é zero:
     * os descontos do ciclo só passam a contar no fechamento.
     */
    public record Resumo(UUID id,
                         LocalDate inicio,
                         LocalDate fim,
                         StatusCiclo status,
                         Instant fechadoEm,
                         long quantidade,
                         String totalBruto,
                         String totalComissao,
                         String totalDescontosLancamentos,
                         String totalDescontosCiclo,
                         String totalLiquido,
                         Long versao) {
    }
}

package com.mkmateus.api.dashboard;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class DashboardDtos {
    private DashboardDtos() {
    }

    public record Identificador(UUID id, String nome) {
    }

    public record ServicoComissao(Identificador servico, String comissao) {
    }

    public record CicloResumo(UUID id, LocalDate inicio, LocalDate fim, String status,
                              String totalBruto, String comissao, String descontos,
                              String liquido, long quantidade, String ticketMedio,
                              IdentificadorComissao servicoMaisRentavel) {
    }

    public record IdentificadorComissao(UUID id, String nome, String comissao) {
    }

    public record Variacao(String comissaoPercentual, String liquidoPercentual) {
    }

    public record Evolucao(LocalDate inicio, LocalDate fim, String status,
                           String comissao, String liquido) {
    }

    public record ClienteTop(IdentificadorComissao cliente) {
    }

    public record Acumulado(String totalComissoes, long totalLancamentos, long clientesAtivos,
                            IdentificadorComissao clienteTop, long ciclosFechados) {
    }

    public record Resposta(CicloResumo cicloAtual, CicloResumo cicloAnterior,
                           Variacao variacao, List<Evolucao> evolucao, Acumulado acumulado) {
    }
}

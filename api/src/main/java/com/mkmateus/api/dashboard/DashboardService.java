package com.mkmateus.api.dashboard;

import com.mkmateus.api.ciclo.Ciclo;
import com.mkmateus.api.ciclo.CicloService;
import com.mkmateus.api.ciclo.ConfiguracaoCicloRepository;
import com.mkmateus.api.ciclo.Periodo;
import com.mkmateus.api.ciclo.CicloCalculator;
import com.mkmateus.api.ciclo.RegraCiclo;
import com.mkmateus.api.common.security.UsuarioAtual;
import com.mkmateus.api.common.tempo.TempoService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class DashboardService {
    private final UsuarioAtual atual;
    private final TempoService tempo;
    private final CicloService ciclos;
    private final ConfiguracaoCicloRepository configuracoes;
    private final ResumoCicloQuery resumo;

    public DashboardService(UsuarioAtual atual, TempoService tempo, CicloService ciclos,
                            ConfiguracaoCicloRepository configuracoes, ResumoCicloQuery resumo) {
        this.atual = atual;
        this.tempo = tempo;
        this.ciclos = ciclos;
        this.configuracoes = configuracoes;
        this.resumo = resumo;
    }

    @Transactional
    public DashboardDtos.Resposta obter(int ciclosSolicitados) {
        UUID usuarioId = atual.id();
        int quantidadeCiclos = Math.min(Math.max(ciclosSolicitados, 1), 24);
        Ciclo cicloAtual = ciclos.obterOuCriar(usuarioId, tempo.hoje());
        return obter(usuarioId, cicloAtual, quantidadeCiclos);
    }

    private DashboardDtos.Resposta obter(UUID usuarioId, Ciclo cicloAtual, int quantidadeCiclos) {
        ResumoCicloQuery.PeriodoResumo atual = resumo.calcular(
                usuarioId, cicloAtual.getDataInicio(), cicloAtual.getDataFim());

        List<RegraCiclo> regras = configuracoes.findByUsuarioIdOrderByVigenteAPartirDeAsc(usuarioId).stream()
                .map(c -> c.comoRegra()).toList();
        Periodo periodoAnterior = regras.isEmpty() ? null
                : CicloCalculator.calcular(regras, cicloAtual.getDataInicio().minusDays(1));
        DashboardDtos.CicloResumo anteriorDto = null;
        if (periodoAnterior != null) {
            ResumoCicloQuery.PeriodoResumo anterior = resumo.calcular(
                    usuarioId, periodoAnterior.inicio(), periodoAnterior.fim());
            boolean existe = anterior.id() != null || anterior.quantidade() > 0;
            if (existe) {
                anteriorDto = ciclo(anterior, usuarioId);
            }
        }

        DashboardDtos.CicloResumo atualDto = ciclo(atual, usuarioId);
        DashboardDtos.Variacao variacao = variacao(atualDto, anteriorDto);

        List<DashboardDtos.Evolucao> evolucao = new ArrayList<>();
        LocalDate inicioCursor = cicloAtual.getDataInicio();
        Periodo periodoCursor = new Periodo(cicloAtual.getDataInicio(), cicloAtual.getDataFim());
        evolucao.add(evolucao(resumo.calcular(usuarioId, periodoCursor.inicio(), periodoCursor.fim())));

        for (int i = 1; i < quantidadeCiclos; i++) {
            LocalDate anteriorInicio = inicioCursor.minusDays(1);
            Periodo periodo = regras.isEmpty()
                    ? null
                    : CicloCalculator.calcular(regras, anteriorInicio);
            if (periodo == null) {
                break;
            }
            evolucao.add(0, evolucao(resumo.calcular(usuarioId, periodo.inicio(), periodo.fim())));
            inicioCursor = periodo.inicio();
        }
        if (evolucao.size() > quantidadeCiclos) {
            evolucao = evolucao.subList(evolucao.size() - quantidadeCiclos, evolucao.size());
        }

        BigDecimal totalComissoes = resumo.somarComissoes(usuarioId);
        ResumoCicloQuery.Identificado clienteTop = resumo.clienteTop(usuarioId);
        DashboardDtos.IdentificadorComissao clienteDto = clienteTop == null ? null
                : new DashboardDtos.IdentificadorComissao(clienteTop.id(), clienteTop.nome(),
                        dinheiro(clienteTop.comissao()));
        DashboardDtos.Acumulado acumulado = new DashboardDtos.Acumulado(
                dinheiro(totalComissoes),
                resumo.contarLancamentos(usuarioId),
                resumo.contarClientesAtivos(usuarioId),
                clienteDto,
                resumo.contarCiclosFechados(usuarioId));

        return new DashboardDtos.Resposta(atualDto, anteriorDto, variacao, evolucao, acumulado);
    }

    private DashboardDtos.CicloResumo ciclo(ResumoCicloQuery.PeriodoResumo r, UUID usuarioId) {
        String ticket = r.quantidade() == 0 ? "0.00"
                : dinheiro(r.bruto().divide(BigDecimal.valueOf(r.quantidade()), 2, RoundingMode.HALF_UP));
        ResumoCicloQuery.Identificado servico = resumo.servicoMaisRentavel(
                usuarioId, r.inicio(), r.fim());
        DashboardDtos.IdentificadorComissao servicoDto = servico == null ? null
                : new DashboardDtos.IdentificadorComissao(servico.id(), servico.nome(),
                        dinheiro(servico.comissao()));
        return new DashboardDtos.CicloResumo(r.id(), r.inicio(), r.fim(), r.status().name(),
                dinheiro(r.bruto()), dinheiro(r.comissao()), dinheiro(r.descontos()),
                dinheiro(r.liquido()), r.quantidade(), ticket, servicoDto);
    }

    private DashboardDtos.Variacao variacao(DashboardDtos.CicloResumo atual,
                                            DashboardDtos.CicloResumo anterior) {
        if (anterior == null) {
            return new DashboardDtos.Variacao(null, null);
        }
        BigDecimal comissaoAnterior = new BigDecimal(anterior.comissao());
        BigDecimal liquidoAnterior = new BigDecimal(anterior.liquido());
        String comissao = comissaoAnterior.signum() == 0 ? null
                : percentual(new BigDecimal(atual.comissao()).subtract(comissaoAnterior),
                        comissaoAnterior);
        String liquido = liquidoAnterior.signum() == 0 ? null
                : percentual(new BigDecimal(atual.liquido()).subtract(liquidoAnterior),
                        liquidoAnterior);
        return new DashboardDtos.Variacao(comissao, liquido);
    }

    private DashboardDtos.Evolucao evolucao(ResumoCicloQuery.PeriodoResumo r) {
        return new DashboardDtos.Evolucao(r.inicio(), r.fim(), r.status().name(),
                dinheiro(r.comissao()), dinheiro(r.liquido()));
    }

    private static String percentual(BigDecimal diferenca, BigDecimal anterior) {
        return diferenca.divide(anterior, 4, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"))
                .setScale(1, RoundingMode.HALF_UP)
                .toPlainString();
    }

    private static String dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}

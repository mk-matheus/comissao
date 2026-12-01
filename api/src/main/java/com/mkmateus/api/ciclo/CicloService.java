package com.mkmateus.api.ciclo;

import com.mkmateus.api.cadastro.CadastroDtos;
import com.mkmateus.api.common.erro.ApiException;
import com.mkmateus.api.common.erro.ErrorCode;
import com.mkmateus.api.common.security.UsuarioAtual;
import com.mkmateus.api.common.tempo.TempoService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CicloService {

    static final int TAMANHO_MAXIMO_PAGINA = 50;

    private final UsuarioAtual atual;
    private final TempoService tempo;
    private final CicloRepository ciclos;
    private final ConfiguracaoCicloRepository configuracoes;
    private final CicloTotaisQuery totaisQuery;

    public CicloService(UsuarioAtual atual, TempoService tempo, CicloRepository ciclos,
                        ConfiguracaoCicloRepository configuracoes, CicloTotaisQuery totaisQuery) {
        this.atual = atual;
        this.tempo = tempo;
        this.ciclos = ciclos;
        this.configuracoes = configuracoes;
        this.totaisQuery = totaisQuery;
    }

    /**
     * Devolve o ciclo do usuário que contém {@code data}, criando-o se ainda não existir.
     *
     * <p>Seguro para chamadas concorrentes: a inserção é idempotente e a leitura seguinte (nova
     * instantânea em READ COMMITTED) enxerga o ciclo criado por qualquer das requisições.
     * Deve ser chamado dentro de uma transação.
     */
    @Transactional
    public Ciclo obterOuCriar(UUID usuarioId, LocalDate data) {
        var existente = ciclos.findContendo(usuarioId, data);
        if (existente.isPresent()) {
            return existente.get();
        }
        Periodo periodo = CicloCalculator.calcular(regras(usuarioId), data);
        ciclos.inserirSeAusente(UUID.randomUUID(), usuarioId, periodo.inicio(), periodo.fim());
        return ciclos.findContendo(usuarioId, data).orElseThrow(
                () -> new IllegalStateException("Ciclo não encontrado após inserção idempotente"));
    }

    @Transactional
    public CicloDtos.Resumo atual() {
        UUID usuarioId = atual.id();
        return resumos(usuarioId, List.of(obterOuCriar(usuarioId, tempo.hoje()))).get(0);
    }

    @Transactional(readOnly = true)
    public CicloDtos.Resumo obter(UUID id) {
        UUID usuarioId = atual.id();
        Ciclo ciclo = ciclos.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        return resumos(usuarioId, List.of(ciclo)).get(0);
    }

    /** Mais recentes primeiro. Garante a existência do ciclo atual quando o usuário já configurou o ciclo. */
    @Transactional
    public CadastroDtos.Pagina<CicloDtos.Resumo> listar(StatusCiclo status, int page, int size) {
        UUID usuarioId = atual.id();
        if (configuracoes.existsByUsuarioId(usuarioId)) {
            obterOuCriar(usuarioId, tempo.hoje());
        }
        PageRequest pageable = PageRequest.of(page, Math.min(size, TAMANHO_MAXIMO_PAGINA),
                Sort.by(Sort.Order.desc("dataInicio")));
        Page<Ciclo> pagina = status == null
                ? ciclos.findByUsuarioId(usuarioId, pageable)
                : ciclos.findByUsuarioIdAndStatus(usuarioId, status, pageable);
        return new CadastroDtos.Pagina<>(resumos(usuarioId, pagina.getContent()), pagina.getNumber(),
                pagina.getSize(), pagina.getTotalElements(), pagina.getTotalPages());
    }

    private List<RegraCiclo> regras(UUID usuarioId) {
        List<RegraCiclo> regras = configuracoes.findByUsuarioIdOrderByVigenteAPartirDeAsc(usuarioId).stream()
                .map(ConfiguracaoCiclo::comoRegra)
                .toList();
        if (regras.isEmpty()) {
            throw new ApiException(ErrorCode.CICLO_NAO_CONFIGURADO);
        }
        return regras;
    }

    private List<CicloDtos.Resumo> resumos(UUID usuarioId, List<Ciclo> lista) {
        Map<UUID, CicloTotaisQuery.Totais> totais = totaisQuery.calcular(usuarioId,
                lista.stream().map(Ciclo::getId).toList());
        return lista.stream().map(c -> resumo(c, totais.get(c.getId()))).toList();
    }

    /** Ciclo fechado usa os totais gravados no fechamento; aberto usa os calculados na hora. */
    private static CicloDtos.Resumo resumo(Ciclo c, CicloTotaisQuery.Totais calculados) {
        BigDecimal bruto;
        BigDecimal comissao;
        BigDecimal descontosLancamentos;
        BigDecimal descontosCiclo;
        BigDecimal liquido;
        if (c.getStatus() == StatusCiclo.FECHADO) {
            bruto = zeroSeNulo(c.getTotalBruto());
            comissao = zeroSeNulo(c.getTotalComissao());
            descontosLancamentos = zeroSeNulo(c.getTotalDescontosLancamentos());
            descontosCiclo = zeroSeNulo(c.getTotalDescontosCiclo());
            liquido = zeroSeNulo(c.getTotalLiquido());
        } else {
            bruto = calculados.bruto();
            comissao = calculados.comissao();
            descontosLancamentos = calculados.descontosLancamentos();
            descontosCiclo = BigDecimal.ZERO;
            liquido = comissao.subtract(descontosLancamentos);
        }
        return new CicloDtos.Resumo(c.getId(), c.getDataInicio(), c.getDataFim(), c.getStatus(), c.getFechadoEm(),
                calculados.quantidade(), dinheiro(bruto), dinheiro(comissao), dinheiro(descontosLancamentos),
                dinheiro(descontosCiclo), dinheiro(liquido), c.getVersao());
    }

    private static BigDecimal zeroSeNulo(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private static String dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}

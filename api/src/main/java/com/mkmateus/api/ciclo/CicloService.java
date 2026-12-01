package com.mkmateus.api.ciclo;

import com.mkmateus.api.cadastro.CadastroDtos;
import com.mkmateus.api.common.erro.ApiException;
import com.mkmateus.api.common.erro.ErrorCode;
import com.mkmateus.api.common.security.UsuarioAtual;
import com.mkmateus.api.common.tempo.TempoService;
import com.mkmateus.api.desconto.CalculadoraDesconto;
import com.mkmateus.api.desconto.Desconto;
import com.mkmateus.api.desconto.DescontoRepository;
import com.mkmateus.api.desconto.TipoDesconto;
import com.mkmateus.api.desconto.TipoDescontoRepository;
import com.mkmateus.api.lancamento.Lancamento;
import com.mkmateus.api.lancamento.LancamentoRepository;
import com.mkmateus.api.usuario.Usuario;
import com.mkmateus.api.usuario.UsuarioRepository;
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
import java.time.Instant;

@Service
public class CicloService {

    static final int TAMANHO_MAXIMO_PAGINA = 50;

    private final UsuarioAtual atual;
    private final TempoService tempo;
    private final CicloRepository ciclos;
    private final ConfiguracaoCicloRepository configuracoes;
    private final CicloTotaisQuery totaisQuery;
    private final LancamentoRepository lancamentos;
    private final DescontoRepository descontos;
    private final TipoDescontoRepository tiposDesconto;
    private final UsuarioRepository usuarios;

    public CicloService(UsuarioAtual atual, TempoService tempo, CicloRepository ciclos,
                        ConfiguracaoCicloRepository configuracoes, CicloTotaisQuery totaisQuery,
                        LancamentoRepository lancamentos, DescontoRepository descontos,
                        TipoDescontoRepository tiposDesconto, UsuarioRepository usuarios) {
        this.atual = atual;
        this.tempo = tempo;
        this.ciclos = ciclos;
        this.configuracoes = configuracoes;
        this.totaisQuery = totaisQuery;
        this.lancamentos = lancamentos;
        this.descontos = descontos;
        this.tiposDesconto = tiposDesconto;
        this.usuarios = usuarios;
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
        CicloDtos.Resumo resumo = resumos(usuarioId, List.of(ciclo)).get(0);
        return withDescontos(resumo, usuarioId, ciclo);
    }

    @Transactional
    public CicloDtos.Resumo fechar(UUID id, CicloDtos.FecharRequest request) {
        UUID usuarioId = atual.id();
        // Ordem fixa de bloqueios: ciclo primeiro, lançamentos depois.
        Ciclo ciclo = ciclos.findBloqueadoPorIdEUsuario(id, usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        if (ciclo.getStatus() == StatusCiclo.FECHADO) {
            throw new ApiException(ErrorCode.CICLO_JA_FECHADO);
        }

        List<Lancamento> ativos = lancamentos.bloquearAtivosPorCiclo(usuarioId, ciclo.getId());
        BigDecimal bruto = ativos.stream().map(Lancamento::getValorBruto)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal comissao = ativos.stream().map(Lancamento::getValorComissao)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);

        BigDecimal descontosLancamentos = BigDecimal.ZERO.setScale(2);
        if (!ativos.isEmpty()) {
            List<UUID> ids = ativos.stream().map(Lancamento::getId).toList();
            descontosLancamentos = descontos.findLancamentoIds(usuarioId, ids).stream()
                    .map(Desconto::getValorCalculado)
                    .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal baseLiquida = comissao.subtract(descontosLancamentos).setScale(2, RoundingMode.HALF_UP);

        Usuario usuario = usuarios.findById(usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        List<CicloDtos.DescontoRequest> requests = request == null || request.descontos() == null
                ? List.of() : request.descontos();
        List<Desconto> novos = new java.util.ArrayList<>();
        BigDecimal totalDescontosCiclo = BigDecimal.ZERO.setScale(2);
        for (CicloDtos.DescontoRequest item : requests) {
            TipoDesconto tipo = tiposDesconto.findByIdAndUsuarioId(item.tipoDescontoId(), usuarioId)
                    .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
            if (!tipo.isAtivo()) {
                throw new ApiException(ErrorCode.TIPO_DESCONTO_INATIVO);
            }
            BigDecimal informado = item.valor().setScale(2, RoundingMode.HALF_UP);
            if (item.modo().name().equals("PERCENTUAL") && informado.compareTo(new BigDecimal("100")) > 0) {
                throw new ApiException(ErrorCode.DESCONTO_EXCEDE_BASE);
            }
            BigDecimal calculado = CalculadoraDesconto.valor(item.modo(), informado, baseLiquida);
            totalDescontosCiclo = totalDescontosCiclo.add(calculado).setScale(2, RoundingMode.HALF_UP);
            novos.add(Desconto.paraCiclo(usuario, tipo, ciclo, item.modo(), informado, calculado, item.descricao()));
        }
        if (!CalculadoraDesconto.somaNaoPassaDaBase(baseLiquida, totalDescontosCiclo)) {
            throw new ApiException(ErrorCode.DESCONTO_EXCEDE_BASE);
        }

        descontos.deleteByCiclo(usuarioId, ciclo.getId());
        novos.forEach(descontos::save);
        BigDecimal liquido = baseLiquida.subtract(totalDescontosCiclo).setScale(2, RoundingMode.HALF_UP);
        ciclo.setStatus(StatusCiclo.FECHADO);
        ciclo.setFechadoEm(Instant.now());
        ciclo.setTotalBruto(bruto);
        ciclo.setTotalComissao(comissao);
        ciclo.setTotalDescontosLancamentos(descontosLancamentos);
        ciclo.setTotalDescontosCiclo(totalDescontosCiclo);
        ciclo.setTotalLiquido(liquido);
        ciclos.saveAndFlush(ciclo);
        return withDescontos(resumos(usuarioId, List.of(ciclo)).get(0), usuarioId, ciclo);
    }

    @Transactional
    public CicloDtos.Resumo reabrir(UUID id) {
        UUID usuarioId = atual.id();
        Ciclo ciclo = ciclos.findBloqueadoPorIdEUsuario(id, usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        if (ciclo.getStatus() != StatusCiclo.FECHADO) {
            throw new ApiException(ErrorCode.CICLO_NAO_FECHADO);
        }
        ciclo.setStatus(StatusCiclo.ABERTO);
        ciclo.setFechadoEm(null);
        ciclo.setTotalBruto(null);
        ciclo.setTotalComissao(null);
        ciclo.setTotalDescontosLancamentos(null);
        ciclo.setTotalDescontosCiclo(null);
        ciclo.setTotalLiquido(null);
        ciclos.saveAndFlush(ciclo);
        return withDescontos(resumos(usuarioId, List.of(ciclo)).get(0), usuarioId, ciclo);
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
                dinheiro(descontosCiclo), dinheiro(liquido), c.getVersao(), List.of());
    }

    private CicloDtos.Resumo withDescontos(CicloDtos.Resumo resumo, UUID usuarioId, Ciclo ciclo) {
        List<CicloDtos.DescontoResumo> itens = descontos.findByCiclo(usuarioId, ciclo.getId()).stream()
                .map(d -> new CicloDtos.DescontoResumo(d.getId(), d.getTipoDesconto().getId(),
                        d.getTipoDesconto().getNome(), d.getModo(), dinheiro(d.getValorInformado()),
                        dinheiro(d.getValorCalculado()), d.getDescricao()))
                .toList();
        return new CicloDtos.Resumo(resumo.id(), resumo.inicio(), resumo.fim(), resumo.status(),
                resumo.fechadoEm(), resumo.quantidade(), resumo.totalBruto(), resumo.totalComissao(),
                resumo.totalDescontosLancamentos(), resumo.totalDescontosCiclo(), resumo.totalLiquido(),
                resumo.versao(), itens);
    }

    private static BigDecimal zeroSeNulo(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private static String dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}

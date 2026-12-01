package com.mkmateus.api.lancamento;

import com.mkmateus.api.cadastro.CadastroDtos;
import com.mkmateus.api.ciclo.Ciclo;
import com.mkmateus.api.ciclo.CicloRepository;
import com.mkmateus.api.ciclo.CicloService;
import com.mkmateus.api.ciclo.StatusCiclo;
import com.mkmateus.api.cliente.Cliente;
import com.mkmateus.api.cliente.ClienteRepository;
import com.mkmateus.api.common.erro.ApiException;
import com.mkmateus.api.common.erro.ErrorCode;
import com.mkmateus.api.common.security.UsuarioAtual;
import com.mkmateus.api.common.tempo.TempoService;
import com.mkmateus.api.desconto.CalculadoraDesconto;
import com.mkmateus.api.desconto.Desconto;
import com.mkmateus.api.desconto.DescontoRepository;
import com.mkmateus.api.desconto.TipoDesconto;
import com.mkmateus.api.desconto.TipoDescontoRepository;
import com.mkmateus.api.servico.Servico;
import com.mkmateus.api.servico.ServicoRepository;
import com.mkmateus.api.usuario.Usuario;
import com.mkmateus.api.usuario.UsuarioRepository;
import jakarta.persistence.OptimisticLockException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class LancamentoService {
    private static final int TAMANHO_MAXIMO_PAGINA = 100;

    private final UsuarioAtual atual;
    private final TempoService tempo;
    private final UsuarioRepository usuarios;
    private final ServicoRepository servicos;
    private final ClienteRepository clientes;
    private final TipoDescontoRepository tiposDesconto;
    private final LancamentoRepository lancamentos;
    private final DescontoRepository descontos;
    private final CicloRepository ciclos;
    private final CicloService cicloService;

    public LancamentoService(UsuarioAtual atual, TempoService tempo, UsuarioRepository usuarios,
                             ServicoRepository servicos, ClienteRepository clientes,
                             TipoDescontoRepository tiposDesconto, LancamentoRepository lancamentos,
                             DescontoRepository descontos, CicloRepository ciclos, CicloService cicloService) {
        this.atual = atual;
        this.tempo = tempo;
        this.usuarios = usuarios;
        this.servicos = servicos;
        this.clientes = clientes;
        this.tiposDesconto = tiposDesconto;
        this.lancamentos = lancamentos;
        this.descontos = descontos;
        this.ciclos = ciclos;
        this.cicloService = cicloService;
    }

    @Transactional
    public LancamentoDtos.Item criar(LancamentoDtos.LancamentoRequest body) {
        UUID usuarioId = atual.id();
        Usuario usuario = usuarios.findById(usuarioId).orElseThrow(
                () -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        validarData(body.data());
        Servico servico = buscarServico(usuarioId, body.servicoId());
        Cliente cliente = buscarCliente(usuarioId, body.clienteId());
        Ciclo ciclo = cicloService.obterOuCriar(usuarioId, body.data());
        Ciclo cicloBloqueado = ciclos.findBloqueadoPorIdEUsuario(ciclo.getId(), usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        validarAberto(cicloBloqueado);

        BigDecimal comissao = CalculadoraComissao.comissao(body.valorBruto(), body.percentual());
        List<DescontoCalculado> calculados = calcularDescontos(usuarioId, comissao, body.descontos());
        Lancamento lancamento = new Lancamento(usuario, cicloBloqueado, servico, servico.getNome(), cliente,
                body.data(), dinheiro(body.valorBruto()), body.percentual().setScale(2, RoundingMode.HALF_UP),
                comissao, body.observacao());
        lancamento = lancamentos.save(lancamento);
        for (DescontoCalculado desconto : calculados) {
            descontos.save(Desconto.paraLancamento(usuario, desconto.tipo(), lancamento, desconto.modo(),
                    desconto.informado(), desconto.calculado(), desconto.descricao()));
        }
        lancamentos.flush();
        return item(lancamento);
    }

    @Transactional
    public LancamentoDtos.Item editar(UUID id, LancamentoDtos.LancamentoEdicao body) {
        UUID usuarioId = atual.id();
        Usuario usuario = usuarios.findById(usuarioId).orElseThrow(
                () -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        Lancamento lancamento = lancamentos.findByIdAndUsuarioIdAndExcluidoEmIsNull(id, usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        if (!lancamento.getVersao().equals(body.versao())) {
            throw new ApiException(ErrorCode.CONFLITO_VERSAO);
        }
        validarData(body.data());
        Servico servico = buscarServico(usuarioId, body.servicoId());
        Cliente cliente = buscarCliente(usuarioId, body.clienteId());

        Ciclo atualLancamento = ciclos.findBloqueadoPorIdEUsuario(lancamento.getCiclo().getId(), usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        validarAberto(atualLancamento);
        Ciclo destino = cicloService.obterOuCriar(usuarioId, body.data());
        Ciclo destinoBloqueado = destino.getId().equals(atualLancamento.getId())
                ? atualLancamento
                : ciclos.findBloqueadoPorIdEUsuario(destino.getId(), usuarioId)
                        .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        validarAberto(destinoBloqueado);

        BigDecimal comissao = CalculadoraComissao.comissao(body.valorBruto(), body.percentual());
        List<DescontoCalculado> calculados = calcularDescontos(usuarioId, comissao, body.descontos());

        boolean servicoTrocado = !lancamento.getServico().getId().equals(servico.getId());
        lancamento.setCiclo(destinoBloqueado);
        lancamento.setCliente(cliente);
        lancamento.setServico(servico);
        if (servicoTrocado) {
            lancamento.setServicoNome(servico.getNome());
        }
        lancamento.setData(body.data());
        lancamento.setValorBruto(dinheiro(body.valorBruto()));
        lancamento.setPercentual(body.percentual().setScale(2, RoundingMode.HALF_UP));
        lancamento.setValorComissao(comissao);
        lancamento.setObservacao(body.observacao());

        descontos.deleteByLancamento(usuarioId, lancamento.getId());
        try {
            lancamento = lancamentos.saveAndFlush(lancamento);
        } catch (ObjectOptimisticLockingFailureException | OptimisticLockException ex) {
            throw new ApiException(ErrorCode.CONFLITO_VERSAO);
        }
        for (DescontoCalculado desconto : calculados) {
            descontos.save(Desconto.paraLancamento(usuario, desconto.tipo(), lancamento, desconto.modo(),
                    desconto.informado(), desconto.calculado(), desconto.descricao()));
        }
        descontos.flush();
        return item(lancamento);
    }

    @Transactional
    public void excluir(UUID id) {
        UUID usuarioId = atual.id();
        Lancamento lancamento = lancamentos.findByIdAndUsuarioIdAndExcluidoEmIsNull(id, usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        Ciclo ciclo = ciclos.findBloqueadoPorIdEUsuario(lancamento.getCiclo().getId(), usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        validarAberto(ciclo);
        lancamento.setExcluidoEm(Instant.now());
        lancamentos.save(lancamento);
    }

    @Transactional(readOnly = true)
    public LancamentoDtos.Item obter(UUID id) {
        UUID usuarioId = atual.id();
        Lancamento lancamento = lancamentos.findByIdAndUsuarioIdAndExcluidoEmIsNull(id, usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        return item(lancamento);
    }

    @Transactional(readOnly = true)
    public LancamentoDtos.Pagina<LancamentoDtos.Item> listar(LocalDate de, LocalDate ate, UUID cicloId,
                                                              UUID servicoId, UUID clienteId,
                                                              int page, int size) {
        UUID usuarioId = atual.id();
        PageRequest pageable = PageRequest.of(page, Math.min(size, TAMANHO_MAXIMO_PAGINA),
                Sort.by(Sort.Order.desc("data"), Sort.Order.desc("criadoEm")));
        Page<Lancamento> pagina = lancamentos.listar(usuarioId, de, ate, cicloId, servicoId, clienteId, pageable);
        LancamentoDtos.Resumo resumo = resumo(usuarioId, de, ate, cicloId, servicoId, clienteId);
        return new LancamentoDtos.Pagina<>(itens(pagina.getContent()), pagina.getNumber(), pagina.getSize(),
                pagina.getTotalElements(), pagina.getTotalPages(), resumo);
    }

    @Transactional(readOnly = true)
    public LancamentoDtos.Pagina<LancamentoDtos.Item> listarDoCliente(UUID clienteId, int page, int size) {
        UUID usuarioId = atual.id();
        clientes.findByIdAndUsuarioId(clienteId, usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        return listar(null, null, null, null, clienteId, page, size);
    }

    @Transactional(readOnly = true)
    public CadastroDtos.ClientePerfil perfilCliente(UUID clienteId) {
        UUID usuarioId = atual.id();
        clientes.findByIdAndUsuarioId(clienteId, usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        long atendimentos = lancamentos.contarCliente(usuarioId, clienteId);
        BigDecimal comissao = lancamentos.somarComissaoCliente(usuarioId, clienteId);
        LocalDate primeira = lancamentos.primeiraVisitaCliente(usuarioId, clienteId);
        LocalDate ultima = lancamentos.ultimaVisitaCliente(usuarioId, clienteId);
        return new CadastroDtos.ClientePerfil(atendimentos, texto(comissao), primeira, ultima);
    }

    private void validarData(LocalDate data) {
        if (data.isAfter(tempo.hoje())) {
            throw new ApiException(ErrorCode.DATA_FUTURA);
        }
    }

    private Servico buscarServico(UUID usuarioId, UUID id) {
        Servico servico = servicos.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        if (!servico.isAtivo()) {
            throw new ApiException(ErrorCode.SERVICO_INATIVO);
        }
        return servico;
    }

    private Cliente buscarCliente(UUID usuarioId, UUID id) {
        Cliente cliente = clientes.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
        if (!cliente.isAtivo()) {
            throw new ApiException(ErrorCode.CLIENTE_INATIVO);
        }
        return cliente;
    }

    private void validarAberto(Ciclo ciclo) {
        if (ciclo.getStatus() == StatusCiclo.FECHADO) {
            throw new ApiException(ErrorCode.CICLO_FECHADO, ErrorCode.CICLO_FECHADO.titulo(),
                    Map.of("cicloId", ciclo.getId()));
        }
    }

    private List<DescontoCalculado> calcularDescontos(UUID usuarioId, BigDecimal comissao,
                                                       List<LancamentoDtos.DescontoRequest> requests) {
        if (requests == null) {
            return List.of();
        }
        List<DescontoCalculado> calculados = new ArrayList<>();
        BigDecimal soma = BigDecimal.ZERO.setScale(2);
        for (LancamentoDtos.DescontoRequest request : requests) {
            TipoDesconto tipo = tiposDesconto.findByIdAndUsuarioId(request.tipoDescontoId(), usuarioId)
                    .orElseThrow(() -> new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO));
            if (!tipo.isAtivo()) {
                throw new ApiException(ErrorCode.TIPO_DESCONTO_INATIVO);
            }
            BigDecimal informado = request.valor().setScale(2, RoundingMode.HALF_UP);
            BigDecimal calculado = CalculadoraDesconto.valor(request.modo(), informado, comissao);
            soma = soma.add(calculado).setScale(2, RoundingMode.HALF_UP);
            calculados.add(new DescontoCalculado(tipo, request.modo(), informado, calculado, request.descricao()));
        }
        if (!CalculadoraDesconto.somaNaoPassaDaBase(comissao, soma)) {
            throw new ApiException(ErrorCode.DESCONTO_EXCEDE_BASE);
        }
        return calculados;
    }

    private LancamentoDtos.Resumo resumo(UUID usuarioId, LocalDate de, LocalDate ate, UUID cicloId,
                                         UUID servicoId, UUID clienteId) {
        long quantidade = lancamentos.contarResumo(usuarioId, de, ate, cicloId, servicoId, clienteId);
        BigDecimal bruto = lancamentos.somarBrutoResumo(usuarioId, de, ate, cicloId, servicoId, clienteId);
        BigDecimal comissao = lancamentos.somarComissaoResumo(usuarioId, de, ate, cicloId, servicoId, clienteId);
        BigDecimal descontosTotal = descontos.somarLancamentos(usuarioId, de, ate, cicloId, servicoId, clienteId);
        BigDecimal liquido = CalculadoraDesconto.liquido(comissao, descontosTotal);
        return new LancamentoDtos.Resumo(quantidade, texto(bruto), texto(comissao),
                texto(descontosTotal), texto(liquido));
    }

    private List<LancamentoDtos.Item> itens(List<Lancamento> pagina) {
        if (pagina.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = pagina.stream().map(Lancamento::getId).toList();
        Map<UUID, List<com.mkmateus.api.desconto.Desconto>> porLancamento = new LinkedHashMap<>();
        for (UUID id : ids) {
            porLancamento.put(id, new ArrayList<>());
        }
        for (com.mkmateus.api.desconto.Desconto desconto : descontos.findLancamentoIds(atual.id(), ids)) {
            porLancamento.computeIfAbsent(desconto.getLancamento().getId(), key -> new ArrayList<>()).add(desconto);
        }
        return pagina.stream().map(l -> item(l, porLancamento.getOrDefault(l.getId(), List.of()))).toList();
    }

    private LancamentoDtos.Item item(Lancamento lancamento) {
        return item(lancamento, descontos.findByLancamento(atual.id(), lancamento.getId()));
    }

    private LancamentoDtos.Item item(Lancamento lancamento, List<com.mkmateus.api.desconto.Desconto> lista) {
        BigDecimal total = lista.stream().map(com.mkmateus.api.desconto.Desconto::getValorCalculado)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal liquido = CalculadoraDesconto.liquido(lancamento.getValorComissao(), total);
        List<LancamentoDtos.ResumoDesconto> descontosItem = lista.stream()
                .map(d -> new LancamentoDtos.ResumoDesconto(d.getId(),
                        new LancamentoDtos.Identificador(d.getTipoDesconto().getId(), d.getTipoDesconto().getNome()),
                        d.getModo(), texto(d.getValorInformado()), texto(d.getValorCalculado()), d.getDescricao()))
                .toList();
        return new LancamentoDtos.Item(lancamento.getId(), lancamento.getData(),
                new LancamentoDtos.Identificador(lancamento.getServico().getId(), lancamento.getServico().getNome()),
                new LancamentoDtos.Identificador(lancamento.getCliente().getId(), lancamento.getCliente().getNome()),
                texto(lancamento.getValorBruto()), texto(lancamento.getPercentual()),
                texto(lancamento.getValorComissao()), descontosItem, texto(total), texto(liquido),
                new LancamentoDtos.CicloIdentificador(lancamento.getCiclo().getId(),
                        lancamento.getCiclo().getDataInicio(), lancamento.getCiclo().getDataFim()),
                lancamento.getVersao());
    }

    private static BigDecimal dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private static String texto(BigDecimal valor) {
        return dinheiro(valor).toPlainString();
    }

    private record DescontoCalculado(TipoDesconto tipo, com.mkmateus.api.desconto.ModoDesconto modo,
                                     BigDecimal informado, BigDecimal calculado, String descricao) {
    }
}

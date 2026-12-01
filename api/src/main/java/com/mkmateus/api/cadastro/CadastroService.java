package com.mkmateus.api.cadastro;

import com.mkmateus.api.cliente.*;
import com.mkmateus.api.common.erro.ApiException;
import com.mkmateus.api.common.erro.ErrorCode;
import com.mkmateus.api.common.security.UsuarioAtual;
import com.mkmateus.api.common.util.NomeNormalizador;
import com.mkmateus.api.ciclo.ConfiguracaoCicloRepository;
import com.mkmateus.api.desconto.*;
import com.mkmateus.api.servico.*;
import com.mkmateus.api.usuario.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class CadastroService {
    private final UsuarioAtual atual;
    private final UsuarioRepository usuarios;
    private final ServicoRepository servicos;
    private final TipoDescontoRepository tipos;
    private final ClienteRepository clientes;
    private final ConfiguracaoCicloRepository configuracoes;
    private final ClienteDuplicateLookup duplicateLookup;

    public CadastroService(UsuarioAtual atual, UsuarioRepository usuarios, ServicoRepository servicos,
                           TipoDescontoRepository tipos, ClienteRepository clientes,
                           ConfiguracaoCicloRepository configuracoes, ClienteDuplicateLookup duplicateLookup) {
        this.atual = atual; this.usuarios = usuarios; this.servicos = servicos; this.tipos = tipos;
        this.clientes = clientes; this.configuracoes = configuracoes; this.duplicateLookup = duplicateLookup;
    }

    @Transactional(readOnly = true)
    public CadastroDtos.Conta conta() {
        Usuario user = usuario();
        return new CadastroDtos.Conta(user.getId().toString(), user.getNome(), user.getUsername(), user.getEmail(),
                user.getSenhaHash() != null, user.getGoogleId() != null, configuracoes.existsByUsuarioId(user.getId()));
    }

    @Transactional
    public CadastroDtos.Conta atualizarConta(CadastroDtos.AtualizarConta request) {
        Usuario user = usuario();
        String username = request.username().toLowerCase(Locale.ROOT);
        if (!username.matches("[a-z0-9._]{3,30}")) throw new ApiException(ErrorCode.VALIDACAO, "Username inválido.");
        usuarios.findByUsername(username).filter(other -> !other.getId().equals(user.getId()))
                .ifPresent(other -> { throw new ApiException(ErrorCode.USERNAME_EM_USO); });
        user.setNome(request.nome().trim()); user.setUsername(username);
        try { usuarios.flush(); }
        catch (DataIntegrityViolationException ex) { throw new ApiException(ErrorCode.USERNAME_EM_USO); }
        return conta();
    }

    @Transactional(readOnly = true)
    public CadastroDtos.Pagina<CadastroDtos.ServicoItem> listarServicos(Boolean ativo, String busca, int page, int size) {
        var result = servicos.listar(atual.id(), ativo, normalizarBusca(busca), page(page, size));
        return pagina(result.map(CadastroService::servico));
    }
    @Transactional
    public CadastroDtos.ServicoItem criarServico(CadastroDtos.ServicoRequest request) {
        var s = servicos.save(new Servico(usuario(), request.nome().trim(), request.valorSugerido())); return servico(s);
    }
    @Transactional
    public CadastroDtos.ServicoItem atualizarServico(UUID id, CadastroDtos.ServicoRequest request) {
        Servico s = servicos.findByIdAndUsuarioId(id, atual.id()).orElseThrow(() -> naoEncontrado());
        s.setNome(request.nome().trim()); s.setValorSugerido(request.valorSugerido()); return servico(s);
    }
    @Transactional
    public CadastroDtos.ServicoItem ativoServico(UUID id, boolean ativo) {
        Servico s = servicos.findByIdAndUsuarioId(id, atual.id()).orElseThrow(() -> naoEncontrado());
        s.setAtivo(ativo); return servico(s);
    }

    @Transactional(readOnly = true)
    public CadastroDtos.Pagina<CadastroDtos.TipoDescontoItem> listarTipos(Boolean ativo, String busca, int page, int size) {
        var result = tipos.listar(atual.id(), ativo, normalizarBusca(busca), page(page, size));
        return pagina(result.map(t -> new CadastroDtos.TipoDescontoItem(t.getId(), t.getNome(), t.isAtivo())));
    }
    @Transactional
    public CadastroDtos.TipoDescontoItem criarTipo(CadastroDtos.TipoDescontoRequest request) {
        var t = tipos.save(new TipoDesconto(usuario(), request.nome().trim())); return tipo(t);
    }
    @Transactional
    public CadastroDtos.TipoDescontoItem atualizarTipo(UUID id, CadastroDtos.TipoDescontoRequest request) {
        TipoDesconto t = tipos.findByIdAndUsuarioId(id, atual.id()).orElseThrow(() -> naoEncontrado());
        t.setNome(request.nome().trim()); return tipo(t);
    }
    @Transactional
    public CadastroDtos.TipoDescontoItem ativoTipo(UUID id, boolean ativo) {
        TipoDesconto t = tipos.findByIdAndUsuarioId(id, atual.id()).orElseThrow(() -> naoEncontrado());
        t.setAtivo(ativo); return tipo(t);
    }

    @Transactional(readOnly = true)
    public CadastroDtos.Pagina<CadastroDtos.ClienteItem> listarClientes(Boolean ativo, String busca, int page, int size) {
        var result = clientes.listar(atual.id(), ativo, NomeNormalizador.normalizar(busca == null ? "" : busca), page(page, size));
        return pagina(result.map(CadastroService::cliente));
    }
    @Transactional(readOnly = true)
    public CadastroDtos.ClienteItem obterCliente(UUID id) {
        Cliente c = clientes.findByIdAndUsuarioId(id, atual.id()).orElseThrow(() -> naoEncontrado());
        return cliente(c);
    }
    @Transactional
    public CadastroDtos.ClienteItem criarCliente(CadastroDtos.ClienteRequest request) {
        UUID userId = atual.id(); String normalized = NomeNormalizador.normalizar(request.nome());
        garantirClienteLivre(userId, normalized, null);
        try {
            Cliente c = clientes.saveAndFlush(new Cliente(usuario(), request.nome().trim(), normalized, request.telefone(), request.observacao()));
            return cliente(c);
        } catch (DataIntegrityViolationException ex) {
            throw duplicado(userId, normalized, request.nome());
        }
    }
    @Transactional
    public CadastroDtos.ClienteItem atualizarCliente(UUID id, CadastroDtos.ClienteRequest request) {
        UUID userId = atual.id(); Cliente c = clientes.findByIdAndUsuarioId(id, userId).orElseThrow(() -> naoEncontrado());
        String normalized = NomeNormalizador.normalizar(request.nome());
        garantirClienteLivre(userId, normalized, id);
        c.setNome(request.nome().trim()); c.setNomeNormalizado(normalized); c.setTelefone(request.telefone()); c.setObservacao(request.observacao());
        try { clientes.flush(); return cliente(c); }
        catch (DataIntegrityViolationException ex) { throw duplicado(userId, normalized, request.nome()); }
    }
    @Transactional
    public CadastroDtos.ClienteItem ativoCliente(UUID id, boolean ativo) {
        Cliente c = clientes.findByIdAndUsuarioId(id, atual.id()).orElseThrow(() -> naoEncontrado());
        c.setAtivo(ativo); return cliente(c);
    }

    private void garantirClienteLivre(UUID userId, String normalized, UUID ignorar) {
        clientes.findByUsuarioIdAndNomeNormalizado(userId, normalized)
                .filter(existing -> ignorar == null || !existing.getId().equals(ignorar))
                .ifPresent(existing -> { throw new ApiException(ErrorCode.CLIENTE_DUPLICADO, ErrorCode.CLIENTE_DUPLICADO.titulo(),
                        Map.of("clienteExistente", new CadastroDtos.ClienteExistente(existing.getId(), existing.getNome(), existing.isAtivo()))); });
    }
    private ApiException duplicado(UUID userId, String normalized, String fallbackName) {
        var existing = duplicateLookup.buscar(userId, normalized);
        Object payload = existing == null ? Map.of("nome", fallbackName, "ativo", true)
                : new CadastroDtos.ClienteExistente(existing.id(), existing.nome(), existing.ativo());
        return new ApiException(ErrorCode.CLIENTE_DUPLICADO, ErrorCode.CLIENTE_DUPLICADO.titulo(), Map.of("clienteExistente", payload));
    }
    private Usuario usuario() { return usuarios.findById(atual.id()).orElseThrow(() -> naoEncontrado()); }
    private ApiException naoEncontrado() { return new ApiException(ErrorCode.RECURSO_NAO_ENCONTRADO); }
    private static CadastroDtos.ServicoItem servico(Servico s) { return new CadastroDtos.ServicoItem(s.getId(), s.getNome(), s.getValorSugerido() == null ? null : s.getValorSugerido().toPlainString(), s.isAtivo()); }
    private static CadastroDtos.TipoDescontoItem tipo(TipoDesconto t) { return new CadastroDtos.TipoDescontoItem(t.getId(), t.getNome(), t.isAtivo()); }
    private static CadastroDtos.ClienteItem cliente(Cliente c) { return new CadastroDtos.ClienteItem(c.getId(), c.getNome(), c.getNomeNormalizado(), c.getTelefone(), c.getObservacao(), c.isAtivo()); }
    private static String normalizarBusca(String busca) { return busca == null ? "" : busca.trim(); }
    private static PageRequest page(int page, int size) { return PageRequest.of(page, Math.min(size, 50), Sort.by(Sort.Order.asc("nome"), Sort.Order.asc("id"))); }
    private static <T> CadastroDtos.Pagina<T> pagina(org.springframework.data.domain.Page<T> p) {
        return new CadastroDtos.Pagina<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
    }
}

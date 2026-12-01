package com.mkmateus.api.ciclo;

import com.mkmateus.api.common.erro.ApiException;
import com.mkmateus.api.common.erro.ErrorCode;
import com.mkmateus.api.common.security.UsuarioAtual;
import com.mkmateus.api.common.tempo.TempoService;
import com.mkmateus.api.usuario.Usuario;
import com.mkmateus.api.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class CicloConfigService {

    private static final LocalDate DATA_INICIAL_MINIMA = LocalDate.of(2000, 1, 1);
    private static final LocalDate DATA_INICIAL_MAXIMA = LocalDate.of(2100, 12, 31);
    private static final int CICLOS_NA_PREVIA = 3;

    private final UsuarioAtual atual;
    private final TempoService tempo;
    private final UsuarioRepository usuarios;
    private final ConfiguracaoCicloRepository configuracoes;

    public CicloConfigService(UsuarioAtual atual, TempoService tempo, UsuarioRepository usuarios,
                              ConfiguracaoCicloRepository configuracoes) {
        this.atual = atual;
        this.tempo = tempo;
        this.usuarios = usuarios;
        this.configuracoes = configuracoes;
    }

    /** Configuração vigente hoje e a troca pendente, quando existe. */
    @Transactional(readOnly = true)
    public CicloDtos.ConfigResposta consultar() {
        LocalDate hoje = tempo.hoje();
        List<ConfiguracaoCiclo> todas = configuracoes.findByUsuarioIdOrderByVigenteAPartirDeAsc(atual.id());
        ConfiguracaoCiclo vigente = null;
        for (ConfiguracaoCiclo c : todas) {
            if (!c.getVigenteAPartirDe().isAfter(hoje)) {
                vigente = c;
            }
        }
        if (vigente == null && !todas.isEmpty()) {
            vigente = todas.get(0);
        }
        ConfiguracaoCiclo pendente = null;
        for (ConfiguracaoCiclo c : todas) {
            if (c.getVigenteAPartirDe().isAfter(hoje) && c != vigente) {
                pendente = c;
                break;
            }
        }
        return new CicloDtos.ConfigResposta(item(vigente), item(pendente));
    }

    /**
     * Primeiro acesso: grava com vigência a partir de hoje. Depois: grava (ou substitui) a troca
     * pendente com vigência no dia seguinte ao fim do ciclo atual, sem alterar o ciclo atual nem os
     * fechados (RN13). A linha do usuário é bloqueada para serializar alterações concorrentes.
     */
    @Transactional
    public CicloDtos.ConfigResposta salvar(CicloDtos.ConfigRequest request) {
        validar(request);
        Usuario usuario = usuarios.bloquearPorId(atual.id())
                .orElseThrow(() -> new ApiException(ErrorCode.NAO_AUTENTICADO));
        LocalDate hoje = tempo.hoje();
        List<ConfiguracaoCiclo> todas = configuracoes.findByUsuarioIdOrderByVigenteAPartirDeAsc(usuario.getId());
        LocalDate vigencia = vigenciaDaNovaRegra(todas, hoje);

        ConfiguracaoCiclo alvo = null;
        for (ConfiguracaoCiclo pendente : todas) {
            if (!pendente.getVigenteAPartirDe().isAfter(hoje)) {
                continue;
            }
            if (alvo == null && pendente.getVigenteAPartirDe().equals(vigencia)) {
                alvo = pendente;
            } else {
                configuracoes.delete(pendente);
            }
        }
        configuracoes.flush();
        LocalDate dataInicial = dataInicial(request);
        if (alvo == null) {
            configuracoes.save(new ConfiguracaoCiclo(usuario, request.tipo(), request.contagem(), dataInicial, vigencia));
        } else {
            alvo.setTipo(request.tipo());
            alvo.setContagem(request.contagem());
            alvo.setDataInicial(dataInicial);
        }
        configuracoes.flush();
        return consultar();
    }

    /** Mostra hoje e os dois ciclos seguintes sob a regra proposta, sem gravar nada. */
    @Transactional(readOnly = true)
    public CicloDtos.Previa previa(CicloDtos.ConfigRequest request) {
        validar(request);
        LocalDate hoje = tempo.hoje();
        List<ConfiguracaoCiclo> todas = configuracoes.findByUsuarioIdOrderByVigenteAPartirDeAsc(atual.id());
        LocalDate vigencia = vigenciaDaNovaRegra(todas, hoje);

        List<RegraCiclo> regras = new ArrayList<>();
        for (ConfiguracaoCiclo c : todas) {
            if (!c.getVigenteAPartirDe().isAfter(hoje)) {
                regras.add(c.comoRegra());
            }
        }
        regras.add(new RegraCiclo(request.tipo(), request.contagem(), dataInicial(request), vigencia));

        List<CicloDtos.PeriodoItem> ciclos = new ArrayList<>();
        LocalDate data = hoje;
        for (int i = 0; i < CICLOS_NA_PREVIA; i++) {
            Periodo periodo = CicloCalculator.calcular(regras, data);
            ciclos.add(new CicloDtos.PeriodoItem(periodo.inicio(), periodo.fim()));
            data = periodo.fim().plusDays(1);
        }
        return new CicloDtos.Previa(vigencia, ciclos);
    }

    /** Hoje no primeiro acesso; senão, o dia seguinte ao fim do ciclo atual (regras já vigentes). */
    private LocalDate vigenciaDaNovaRegra(List<ConfiguracaoCiclo> todas, LocalDate hoje) {
        List<RegraCiclo> vigentes = todas.stream()
                .filter(c -> !c.getVigenteAPartirDe().isAfter(hoje))
                .map(ConfiguracaoCiclo::comoRegra)
                .toList();
        return vigentes.isEmpty() ? hoje : CicloCalculator.calcular(vigentes, hoje).fim().plusDays(1);
    }

    private static LocalDate dataInicial(CicloDtos.ConfigRequest request) {
        return request.contagem() == ContagemCiclo.A_PARTIR_DE_DATA ? request.dataInicial() : null;
    }

    private static void validar(CicloDtos.ConfigRequest request) {
        if (request.contagem() != ContagemCiclo.A_PARTIR_DE_DATA) {
            return;
        }
        LocalDate data = request.dataInicial();
        if (data == null) {
            throw erroCampo("A data inicial é obrigatória quando a contagem é a partir de uma data.");
        }
        if (data.isBefore(DATA_INICIAL_MINIMA) || data.isAfter(DATA_INICIAL_MAXIMA)) {
            throw erroCampo("Informe uma data inicial entre 2000 e 2100.");
        }
    }

    private static ApiException erroCampo(String mensagem) {
        return new ApiException(ErrorCode.VALIDACAO, "Um ou mais campos são inválidos.",
                Map.of("fields", List.of(Map.of("campo", "dataInicial", "mensagem", mensagem))));
    }

    private static CicloDtos.ConfigItem item(ConfiguracaoCiclo c) {
        return c == null ? null
                : new CicloDtos.ConfigItem(c.getTipo(), c.getContagem(), c.getDataInicial(), c.getVigenteAPartirDe());
    }
}

package com.mkmateus.api.ciclo;

import com.jayway.jsonpath.JsonPath;
import com.mkmateus.api.cliente.Cliente;
import com.mkmateus.api.cliente.ClienteRepository;
import com.mkmateus.api.desconto.Desconto;
import com.mkmateus.api.desconto.DescontoRepository;
import com.mkmateus.api.desconto.ModoDesconto;
import com.mkmateus.api.desconto.TipoDesconto;
import com.mkmateus.api.desconto.TipoDescontoRepository;
import com.mkmateus.api.lancamento.Lancamento;
import com.mkmateus.api.lancamento.LancamentoRepository;
import com.mkmateus.api.servico.Servico;
import com.mkmateus.api.servico.ServicoRepository;
import com.mkmateus.api.support.AbstractIntegrationTest;
import com.mkmateus.api.usuario.Usuario;
import com.mkmateus.api.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Hoje fixo em 04/11/2026 (quarta-feira), fuso America/Recife. */
@AutoConfigureMockMvc
@Import(CicloIntegrationTest.RelogioFixo.class)
class CicloIntegrationTest extends AbstractIntegrationTest {

    private static final ZoneId RECIFE = ZoneId.of("America/Recife");
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 4);

    @TestConfiguration
    static class RelogioFixo {
        @Bean
        @Primary
        Clock relogioFixo() {
            return Clock.fixed(HOJE.atTime(12, 0).atZone(RECIFE).toInstant(), RECIFE);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired CicloService cicloService;
    @Autowired ServicoRepository servicos;
    @Autowired ClienteRepository clientes;
    @Autowired TipoDescontoRepository tiposDesconto;
    @Autowired LancamentoRepository lancamentos;
    @Autowired DescontoRepository descontos;

    private Usuario novoUsuario() {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        return usuarios.save(new Usuario("Usuário " + sufixo, "u." + sufixo, sufixo + "@example.com", "senha-hash-teste", null));
    }

    private String bearer(Usuario usuario) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().subject(usuario.getId().toString()).issuedAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(10))).id(UUID.randomUUID().toString()).build();
        return "Bearer " + jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private ResultActions chamarGet(String auth, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", auth));
    }

    private ResultActions chamarPut(String auth, String url, String body) throws Exception {
        return mvc.perform(put(url).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String valor(MvcResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), path);
    }

    private static final String QUINZENAL_CALENDARIO = "{\"tipo\":\"QUINZENAL\",\"contagem\":\"CALENDARIO\"}";
    private static final String SEMANAL_ANCORA_10_11 =
            "{\"tipo\":\"SEMANAL\",\"contagem\":\"A_PARTIR_DE_DATA\",\"dataInicial\":\"2026-11-10\"}";

    private int linhasDeConfiguracao(Usuario usuario) {
        return jdbc.queryForObject("select count(*) from configuracao_ciclo where usuario_id = ?", Integer.class, usuario.getId());
    }

    @Test
    void primeiroAcessoDefineConfiguracaoECriaOCicloAtualSobDemanda() throws Exception {
        Usuario usuario = novoUsuario();
        String auth = bearer(usuario);

        chamarGet(auth, "/api/v1/usuarios/me").andExpect(jsonPath("$.cicloConfigurado").value(false));
        chamarGet(auth, "/api/v1/ciclos/atual").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CICLO_NAO_CONFIGURADO"));
        chamarGet(auth, "/api/v1/ciclos").andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(0));
        chamarGet(auth, "/api/v1/usuarios/me/ciclo-config").andExpect(status().isOk()).andExpect(jsonPath("$.vigente").doesNotExist());

        chamarPut(auth, "/api/v1/usuarios/me/ciclo-config", QUINZENAL_CALENDARIO)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vigente.tipo").value("QUINZENAL"))
                .andExpect(jsonPath("$.vigente.contagem").value("CALENDARIO"))
                .andExpect(jsonPath("$.vigente.vigenteAPartirDe").value("2026-11-04"))
                .andExpect(jsonPath("$.pendente").doesNotExist());
        chamarGet(auth, "/api/v1/usuarios/me").andExpect(jsonPath("$.cicloConfigurado").value(true));

        MvcResult atual = chamarGet(auth, "/api/v1/ciclos/atual").andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value("2026-11-01"))
                .andExpect(jsonPath("$.fim").value("2026-11-15"))
                .andExpect(jsonPath("$.status").value("ABERTO"))
                .andExpect(jsonPath("$.quantidade").value(0))
                .andExpect(jsonPath("$.totalBruto").value("0.00"))
                .andExpect(jsonPath("$.totalLiquido").value("0.00")).andReturn();
        String id = valor(atual, "$.id");
        assertThat(valor(chamarGet(auth, "/api/v1/ciclos/atual").andReturn(), "$.id")).isEqualTo(id);
        chamarGet(auth, "/api/v1/ciclos/" + id).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        chamarGet(auth, "/api/v1/ciclos").andExpect(jsonPath("$.totalElementos").value(1)).andExpect(jsonPath("$.conteudo[0].id").value(id));
    }

    @Test
    void trocaDeConfiguracaoFicaPendenteParaOProximoCicloESubstituiAPendenteAnterior() throws Exception {
        Usuario usuario = novoUsuario();
        String auth = bearer(usuario);
        chamarPut(auth, "/api/v1/usuarios/me/ciclo-config", QUINZENAL_CALENDARIO).andExpect(status().isOk());
        String cicloAtual = valor(chamarGet(auth, "/api/v1/ciclos/atual").andReturn(), "$.id");

        chamarPut(auth, "/api/v1/usuarios/me/ciclo-config", SEMANAL_ANCORA_10_11)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vigente.tipo").value("QUINZENAL"))
                .andExpect(jsonPath("$.vigente.vigenteAPartirDe").value("2026-11-04"))
                .andExpect(jsonPath("$.pendente.tipo").value("SEMANAL"))
                .andExpect(jsonPath("$.pendente.dataInicial").value("2026-11-10"))
                .andExpect(jsonPath("$.pendente.vigenteAPartirDe").value("2026-11-16"));

        // uma segunda troca antes da virada substitui a pendente em vez de acumular
        chamarPut(auth, "/api/v1/usuarios/me/ciclo-config", "{\"tipo\":\"MENSAL\",\"contagem\":\"CALENDARIO\",\"dataInicial\":\"2026-01-01\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendente.tipo").value("MENSAL"))
                .andExpect(jsonPath("$.pendente.dataInicial").doesNotExist())
                .andExpect(jsonPath("$.pendente.vigenteAPartirDe").value("2026-11-16"));
        assertThat(linhasDeConfiguracao(usuario)).isEqualTo(2);

        // o ciclo atual não muda (RN13)
        chamarGet(auth, "/api/v1/ciclos/atual").andExpect(jsonPath("$.id").value(cicloAtual))
                .andExpect(jsonPath("$.inicio").value("2026-11-01")).andExpect(jsonPath("$.fim").value("2026-11-15"));
    }

    @Test
    void previaMostraHojeEOsDoisCiclosSeguintesSemGravarNada() throws Exception {
        Usuario usuario = novoUsuario();
        String auth = bearer(usuario);

        chamarGet(auth, "/api/v1/usuarios/me/ciclo-config/previa?tipo=QUINZENAL&contagem=CALENDARIO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vigenteAPartirDe").value("2026-11-04"))
                .andExpect(jsonPath("$.ciclos.length()").value(3))
                .andExpect(jsonPath("$.ciclos[0].inicio").value("2026-11-01"))
                .andExpect(jsonPath("$.ciclos[0].fim").value("2026-11-15"))
                .andExpect(jsonPath("$.ciclos[1].inicio").value("2026-11-16"))
                .andExpect(jsonPath("$.ciclos[1].fim").value("2026-11-30"))
                .andExpect(jsonPath("$.ciclos[2].inicio").value("2026-12-01"))
                .andExpect(jsonPath("$.ciclos[2].fim").value("2026-12-15"));
        assertThat(linhasDeConfiguracao(usuario)).isZero();

        chamarPut(auth, "/api/v1/usuarios/me/ciclo-config", QUINZENAL_CALENDARIO).andExpect(status().isOk());
        chamarGet(auth, "/api/v1/usuarios/me/ciclo-config/previa?tipo=SEMANAL&contagem=A_PARTIR_DE_DATA&dataInicial=2026-11-10")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vigenteAPartirDe").value("2026-11-16"))
                .andExpect(jsonPath("$.ciclos[0].inicio").value("2026-11-01"))
                .andExpect(jsonPath("$.ciclos[0].fim").value("2026-11-15"))
                .andExpect(jsonPath("$.ciclos[1].inicio").value("2026-11-16"))
                .andExpect(jsonPath("$.ciclos[1].fim").value("2026-11-16"))
                .andExpect(jsonPath("$.ciclos[2].inicio").value("2026-11-17"))
                .andExpect(jsonPath("$.ciclos[2].fim").value("2026-11-23"));
        assertThat(linhasDeConfiguracao(usuario)).isEqualTo(1);

        chamarGet(auth, "/api/v1/usuarios/me/ciclo-config/previa?tipo=SEMANAL&contagem=A_PARTIR_DE_DATA")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDACAO"));
    }

    @Test
    void validaAConfiguracaoDeEntrada() throws Exception {
        String auth = bearer(novoUsuario());
        String url = "/api/v1/usuarios/me/ciclo-config";

        chamarPut(auth, url, "{\"tipo\":\"MENSAL\",\"contagem\":\"A_PARTIR_DE_DATA\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDACAO"))
                .andExpect(jsonPath("$.fields[0].campo").value("dataInicial"));
        chamarPut(auth, url, "{\"tipo\":\"MENSAL\",\"contagem\":\"A_PARTIR_DE_DATA\",\"dataInicial\":\"1999-12-31\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDACAO"));
        chamarPut(auth, url, "{\"tipo\":\"MENSAL\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDACAO"))
                .andExpect(jsonPath("$.fields[0].campo").value("contagem"));
        chamarPut(auth, url, "{\"tipo\":\"DIARIO\",\"contagem\":\"CALENDARIO\"}").andExpect(status().isBadRequest());
        chamarGet(auth, url).andExpect(jsonPath("$.vigente").doesNotExist());

        // no calendário a data inicial é ignorada
        chamarPut(auth, url, "{\"tipo\":\"MENSAL\",\"contagem\":\"CALENDARIO\",\"dataInicial\":\"2026-01-15\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.vigente.dataInicial").doesNotExist());
    }

    @Test
    void ciclosEConfiguracaoFicamIsoladosEntreUsuarios() throws Exception {
        Usuario dono = novoUsuario();
        Usuario outro = novoUsuario();
        String authDono = bearer(dono);
        String authOutro = bearer(outro);
        chamarPut(authDono, "/api/v1/usuarios/me/ciclo-config", QUINZENAL_CALENDARIO).andExpect(status().isOk());
        String cicloDono = valor(chamarGet(authDono, "/api/v1/ciclos/atual").andReturn(), "$.id");

        chamarGet(authOutro, "/api/v1/ciclos/" + cicloDono).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RECURSO_NAO_ENCONTRADO"));
        chamarGet(authOutro, "/api/v1/ciclos").andExpect(jsonPath("$.totalElementos").value(0));
        chamarGet(authOutro, "/api/v1/ciclos/atual").andExpect(status().isUnprocessableEntity());
        chamarGet(authOutro, "/api/v1/usuarios/me/ciclo-config").andExpect(jsonPath("$.vigente").doesNotExist());

        chamarPut(authOutro, "/api/v1/usuarios/me/ciclo-config", "{\"tipo\":\"SEMANAL\",\"contagem\":\"CALENDARIO\"}")
                .andExpect(status().isOk());
        chamarGet(authOutro, "/api/v1/ciclos/atual").andExpect(jsonPath("$.inicio").value("2026-11-02"))
                .andExpect(jsonPath("$.id").value(org.hamcrest.Matchers.not(cicloDono)));
        chamarGet(authDono, "/api/v1/usuarios/me/ciclo-config").andExpect(jsonPath("$.vigente.tipo").value("QUINZENAL"));
        chamarGet(authDono, "/api/v1/ciclos").andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void endpointsExigemAutenticacao() throws Exception {
        for (String url : List.of("/api/v1/ciclos", "/api/v1/ciclos/atual", "/api/v1/ciclos/" + UUID.randomUUID(),
                "/api/v1/usuarios/me/ciclo-config", "/api/v1/usuarios/me/ciclo-config/previa?tipo=MENSAL&contagem=CALENDARIO")) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
        }
        mvc.perform(put("/api/v1/usuarios/me/ciclo-config").contentType(MediaType.APPLICATION_JSON).content(QUINZENAL_CALENDARIO))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void obterOuCriarConcorrenteGeraUmUnicoCicloPorPeriodo() throws Exception {
        Usuario usuario = novoUsuario();
        chamarPut(bearer(usuario), "/api/v1/usuarios/me/ciclo-config", QUINZENAL_CALENDARIO).andExpect(status().isOk());

        int threads = 12;
        int meses = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (int mes = 1; mes <= meses; mes++) {
                LocalDate data = LocalDate.of(2026, mes, 3);
                CountDownLatch largada = new CountDownLatch(1);
                List<Future<UUID>> futuros = new ArrayList<>();
                for (int t = 0; t < threads; t++) {
                    futuros.add(pool.submit(() -> {
                        largada.await();
                        return cicloService.obterOuCriar(usuario.getId(), data).getId();
                    }));
                }
                largada.countDown();
                Set<UUID> idsObservados = new HashSet<>();
                for (Future<UUID> futuro : futuros) {
                    idsObservados.add(futuro.get());
                }
                assertThat(idsObservados).as("mês %d", mes).hasSize(1);
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("select count(*) from ciclo where usuario_id = ?", Integer.class, usuario.getId()))
                .isEqualTo(meses);
        // todos dentro do intervalo esperado e sem sobreposição (garantida também pela restrição EXCLUDE)
        assertThat(jdbc.queryForObject("select count(distinct data_inicio) from ciclo where usuario_id = ?", Integer.class,
                usuario.getId())).isEqualTo(meses);
    }

    @Test
    void alteracoesConcorrentesDeConfiguracaoSaoSerializadas() throws Exception {
        Usuario usuario = novoUsuario();
        String auth = bearer(usuario);
        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch largada = new CountDownLatch(1);
            List<Future<Integer>> futuros = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    return chamarPut(auth, "/api/v1/usuarios/me/ciclo-config", QUINZENAL_CALENDARIO).andReturn().getResponse().getStatus();
                }));
            }
            largada.countDown();
            for (Future<Integer> futuro : futuros) {
                assertThat(futuro.get()).isEqualTo(200);
            }
        } finally {
            pool.shutdownNow();
        }
        // uma vigente (primeiro acesso) e uma única pendente
        assertThat(linhasDeConfiguracao(usuario)).isEqualTo(2);
        chamarGet(auth, "/api/v1/usuarios/me/ciclo-config").andExpect(jsonPath("$.vigente.vigenteAPartirDe").value("2026-11-04"))
                .andExpect(jsonPath("$.pendente.vigenteAPartirDe").value("2026-11-16"));
    }

    @Test
    void listagemEmOrdemDecrescenteComFiltroDeStatusEPaginacaoLimitada() throws Exception {
        Usuario usuario = novoUsuario();
        String auth = bearer(usuario);
        chamarPut(auth, "/api/v1/usuarios/me/ciclo-config", QUINZENAL_CALENDARIO).andExpect(status().isOk());
        cicloService.obterOuCriar(usuario.getId(), LocalDate.of(2026, 9, 1));
        cicloService.obterOuCriar(usuario.getId(), LocalDate.of(2026, 9, 16));
        UUID outubro = cicloService.obterOuCriar(usuario.getId(), LocalDate.of(2026, 10, 1)).getId();
        jdbc.update("""
                update ciclo set status = 'FECHADO', fechado_em = now(), total_bruto = 380.50, total_comissao = 140.25,
                total_descontos_lancamentos = 9.00, total_descontos_ciclo = 6.56, total_liquido = 124.69
                where id = ?
                """, outubro);

        // garante o ciclo atual (novembro) mesmo sem chamar /atual
        chamarGet(auth, "/api/v1/ciclos").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(4))
                .andExpect(jsonPath("$.conteudo[0].inicio").value("2026-11-01"))
                .andExpect(jsonPath("$.conteudo[1].inicio").value("2026-10-01"))
                .andExpect(jsonPath("$.conteudo[2].inicio").value("2026-09-16"))
                .andExpect(jsonPath("$.conteudo[3].inicio").value("2026-09-01"));
        chamarGet(auth, "/api/v1/ciclos?page=1&size=3").andExpect(jsonPath("$.conteudo.length()").value(1))
                .andExpect(jsonPath("$.totalPaginas").value(2));
        chamarGet(auth, "/api/v1/ciclos?size=500").andExpect(jsonPath("$.tamanho").value(50));
        chamarGet(auth, "/api/v1/ciclos?status=ABERTO").andExpect(jsonPath("$.totalElementos").value(3));
        chamarGet(auth, "/api/v1/ciclos?status=FECHADO").andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].id").value(outubro.toString()))
                .andExpect(jsonPath("$.conteudo[0].status").value("FECHADO"))
                .andExpect(jsonPath("$.conteudo[0].totalBruto").value("380.50"))
                .andExpect(jsonPath("$.conteudo[0].totalComissao").value("140.25"))
                .andExpect(jsonPath("$.conteudo[0].totalDescontosLancamentos").value("9.00"))
                .andExpect(jsonPath("$.conteudo[0].totalDescontosCiclo").value("6.56"))
                .andExpect(jsonPath("$.conteudo[0].totalLiquido").value("124.69"));
        chamarGet(auth, "/api/v1/ciclos?status=INEXISTENTE").andExpect(status().isBadRequest());
        chamarGet(auth, "/api/v1/ciclos?size=0").andExpect(status().isBadRequest());
    }

    @Test
    void cicloAbertoCalculaOsTotaisNaHoraIgnorandoExcluidosEOutrosCiclos() throws Exception {
        Usuario usuario = novoUsuario();
        String auth = bearer(usuario);
        chamarPut(auth, "/api/v1/usuarios/me/ciclo-config", QUINZENAL_CALENDARIO).andExpect(status().isOk());
        Ciclo novembro = cicloService.obterOuCriar(usuario.getId(), LocalDate.of(2026, 11, 3));
        Ciclo outubro = cicloService.obterOuCriar(usuario.getId(), LocalDate.of(2026, 10, 3));

        Servico servico = servicos.save(new Servico(usuario, "Corte", null));
        Cliente cliente = clientes.save(new Cliente(usuario, "Maria", "maria", null, null));
        TipoDesconto material = tiposDesconto.save(new TipoDesconto(usuario, "Material"));

        Lancamento a = lancamento(usuario, novembro, servico, cliente, "2026-11-02", "100.00", "40", "40.00");
        Lancamento b = lancamento(usuario, novembro, servico, cliente, "2026-11-03", "80.50", "50", "40.25");
        Lancamento excluido = lancamento(usuario, novembro, servico, cliente, "2026-11-03", "999.00", "10", "99.90");
        excluido.setExcluidoEm(Instant.now());
        lancamentos.save(excluido);
        lancamento(usuario, outubro, servico, cliente, "2026-10-03", "500.00", "10", "50.00");
        descontos.save(Desconto.paraLancamento(usuario, material, a, ModoDesconto.PERCENTUAL, new BigDecimal("10"),
                new BigDecimal("4.00"), null));
        descontos.save(Desconto.paraLancamento(usuario, material, b, ModoDesconto.VALOR, new BigDecimal("5.00"),
                new BigDecimal("5.00"), null));
        descontos.save(Desconto.paraLancamento(usuario, material, excluido, ModoDesconto.VALOR, new BigDecimal("9.00"),
                new BigDecimal("9.00"), null));
        // desconto de ciclo só conta no fechamento (B7)
        descontos.save(Desconto.paraCiclo(usuario, material, novembro, ModoDesconto.VALOR, new BigDecimal("7.00"),
                new BigDecimal("7.00"), null));

        chamarGet(auth, "/api/v1/ciclos/" + novembro.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidade").value(2))
                .andExpect(jsonPath("$.totalBruto").value("180.50"))
                .andExpect(jsonPath("$.totalComissao").value("80.25"))
                .andExpect(jsonPath("$.totalDescontosLancamentos").value("9.00"))
                .andExpect(jsonPath("$.totalDescontosCiclo").value("0.00"))
                .andExpect(jsonPath("$.totalLiquido").value("71.25"));
        chamarGet(auth, "/api/v1/ciclos/" + outubro.getId())
                .andExpect(jsonPath("$.quantidade").value(1))
                .andExpect(jsonPath("$.totalComissao").value("50.00"))
                .andExpect(jsonPath("$.totalDescontosLancamentos").value("0.00"))
                .andExpect(jsonPath("$.totalLiquido").value("50.00"));

        // a listagem devolve os mesmos números
        MvcResult lista = chamarGet(auth, "/api/v1/ciclos").andReturn();
        List<String> comissoes = JsonPath.read(lista.getResponse().getContentAsString(), "$.conteudo[*].totalComissao");
        assertThat(comissoes).containsExactly("80.25", "50.00");

        // ciclo fechado usa os totais gravados, não os calculados
        jdbc.update("update ciclo set status = 'FECHADO', fechado_em = now(), total_bruto = 1.00, total_comissao = 1.00, "
                + "total_descontos_lancamentos = 0.00, total_descontos_ciclo = 0.00, total_liquido = 1.00 where id = ?",
                novembro.getId());
        chamarGet(auth, "/api/v1/ciclos/" + novembro.getId()).andExpect(jsonPath("$.totalComissao").value("1.00"))
                .andExpect(jsonPath("$.quantidade").value(2));
    }

    private Lancamento lancamento(Usuario usuario, Ciclo ciclo, Servico servico, Cliente cliente, String data,
                                  String bruto, String percentual, String comissao) {
        return lancamentos.save(new Lancamento(usuario, ciclo, servico, servico.getNome(), cliente, LocalDate.parse(data),
                new BigDecimal(bruto), new BigDecimal(percentual), new BigDecimal(comissao), null));
    }
}

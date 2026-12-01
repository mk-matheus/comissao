package com.mkmateus.api.lancamento;

import com.mkmateus.api.common.tempo.TempoService;
import com.mkmateus.api.support.AbstractIntegrationTest;
import com.mkmateus.api.usuario.Usuario;
import com.mkmateus.api.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class LancamentoIntegrationTest extends AbstractIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired TempoService tempo;

    @Test
    void criaEditaListaEExcluiLancamentoComDesconto() throws Exception {
        Usuario usuario = usuarios.save(new Usuario("Lançamento", "lanc." + UUID.randomUUID().toString().substring(0, 8),
                "lancamento-" + UUID.randomUUID() + "@example.com", "senha-hash-teste", null));
        String auth = bearer(usuario.getId());

        mvc.perform(put("/api/v1/usuarios/me/ciclo-config").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"MENSAL\",\"contagem\":\"CALENDARIO\"}"))
                .andExpect(status().isOk());

        String servicoId = id(mvc.perform(post("/api/v1/servicos").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Corte\",\"valorSugerido\":\"100.00\"}")
                ).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String clienteId = id(mvc.perform(post("/api/v1/clientes").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Cliente B6\"}")
                ).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String tipoId = id(mvc.perform(post("/api/v1/tipos-desconto").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Material\"}")
                ).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        String body = "{\"servicoId\":\"" + servicoId + "\",\"clienteId\":\"" + clienteId
                + "\",\"data\":\"" + tempo.hoje() + "\",\"valorBruto\":\"100.00\",\"percentual\":\"33.33\","
                + "\"observacao\":\"Teste B6\",\"descontos\":[{\"tipoDescontoId\":\"" + tipoId
                + "\",\"modo\":\"PERCENTUAL\",\"valor\":\"10\",\"descricao\":\"Material\"}]}";
        var criado = mvc.perform(post("/api/v1/lancamentos").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.comissao").value("33.33"))
                .andExpect(jsonPath("$.totalDescontos").value("3.33"))
                .andExpect(jsonPath("$.liquido").value("30.00"))
                .andReturn();
        String lancamentoJson = criado.getResponse().getContentAsString();
        String lancamentoId = id(lancamentoJson);

        mvc.perform(get("/api/v1/lancamentos").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].id").value(lancamentoId))
                .andExpect(jsonPath("$.resumo.quantidade").value(1));

        String editar = "{\"servicoId\":\"" + servicoId + "\",\"clienteId\":\"" + clienteId
                + "\",\"data\":\"" + tempo.hoje() + "\",\"valorBruto\":\"150.00\",\"percentual\":\"40\","
                + "\"descontos\":[{\"tipoDescontoId\":\"" + tipoId
                + "\",\"modo\":\"VALOR\",\"valor\":\"5.00\"}],\"versao\":0}";
        mvc.perform(put("/api/v1/lancamentos/" + lancamentoId).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(editar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comissao").value("60.00"))
                .andExpect(jsonPath("$.liquido").value("55.00"));

        mvc.perform(delete("/api/v1/lancamentos/" + lancamentoId).header("Authorization", auth))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/lancamentos/" + lancamentoId).header("Authorization", auth))
                .andExpect(status().isNotFound());
    }

    @Test
    void fechaReabreERecalculaTotaisDoCiclo() throws Exception {
        Usuario usuario = usuarios.save(new Usuario("Fechamento", "fecha." + UUID.randomUUID().toString().substring(0, 8),
                "fechamento-" + UUID.randomUUID() + "@example.com", "senha-hash-teste", null));
        String auth = bearer(usuario.getId());

        mvc.perform(put("/api/v1/usuarios/me/ciclo-config").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"MENSAL\",\"contagem\":\"CALENDARIO\"}"))
                .andExpect(status().isOk());

        String servicoId = id(mvc.perform(post("/api/v1/servicos").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Servico B7\",\"valorSugerido\":\"100.00\"}")
                ).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String clienteId = id(mvc.perform(post("/api/v1/clientes").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Cliente B7\"}")
                ).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String materialId = id(mvc.perform(post("/api/v1/tipos-desconto").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Material B7\"}")
                ).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        String a = "{\"servicoId\":\"" + servicoId + "\",\"clienteId\":\"" + clienteId
                + "\",\"data\":\"" + tempo.hoje() + "\",\"valorBruto\":\"100.00\",\"percentual\":\"40\","
                + "\"descontos\":[{\"tipoDescontoId\":\"" + materialId
                + "\",\"modo\":\"PERCENTUAL\",\"valor\":\"10\"}]}";
        var lancamentoA = mvc.perform(post("/api/v1/lancamentos").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(a))
                .andExpect(status().isCreated()).andReturn();
        String cicloId = com.jayway.jsonpath.JsonPath.read(
                lancamentoA.getResponse().getContentAsString(), "$.ciclo.id");

        String b = "{\"servicoId\":\"" + servicoId + "\",\"clienteId\":\"" + clienteId
                + "\",\"data\":\"" + tempo.hoje() + "\",\"valorBruto\":\"80.50\",\"percentual\":\"50\","
                + "\"descontos\":[{\"tipoDescontoId\":\"" + materialId
                + "\",\"modo\":\"VALOR\",\"valor\":\"5.00\"}]}";
        mvc.perform(post("/api/v1/lancamentos").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(b))
                .andExpect(status().isCreated());

        String c = "{\"servicoId\":\"" + servicoId + "\",\"clienteId\":\"" + clienteId
                + "\",\"data\":\"" + tempo.hoje() + "\",\"valorBruto\":\"200.00\",\"percentual\":\"30\","
                + "\"descontos\":[]}";
        mvc.perform(post("/api/v1/lancamentos").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(c))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/v1/ciclos/" + cicloId + "/fechar").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descontos\":[{\"tipoDescontoId\":\"" + materialId
                                + "\",\"modo\":\"PERCENTUAL\",\"valor\":\"5\",\"descricao\":\"Fechamento\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FECHADO"))
                .andExpect(jsonPath("$.totalBruto").value("380.50"))
                .andExpect(jsonPath("$.totalComissao").value("140.25"))
                .andExpect(jsonPath("$.totalDescontosLancamentos").value("9.00"))
                .andExpect(jsonPath("$.totalDescontosCiclo").value("6.56"))
                .andExpect(jsonPath("$.totalLiquido").value("124.69"))
                .andExpect(jsonPath("$.descontos[0].valorCalculado").value("6.56"));

        mvc.perform(post("/api/v1/ciclos/" + cicloId + "/fechar").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"descontos\":[]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CICLO_JA_FECHADO"));

        mvc.perform(post("/api/v1/ciclos/" + cicloId + "/reabrir").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ABERTO"))
                .andExpect(jsonPath("$.descontos[0].valorInformado").value("5.00"));

        mvc.perform(post("/api/v1/ciclos/" + cicloId + "/fechar").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"descontos\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalLiquido").value("131.25"));
    }

    private String bearer(UUID userId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(10)))
                .id(UUID.randomUUID().toString())
                .build();
        return "Bearer " + jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static String id(String json) {
        return com.jayway.jsonpath.JsonPath.read(json, "$.id");
    }
}

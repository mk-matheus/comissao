package com.mkmateus.api.dashboard;

import com.mkmateus.api.support.AbstractIntegrationTest;
import com.mkmateus.api.usuario.Usuario;
import com.mkmateus.api.usuario.UsuarioRepository;
import com.mkmateus.api.common.tempo.TempoService;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class DashboardIntegrationTest extends AbstractIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired TempoService tempo;

    @Test
    void dashboardSemLancamentosDevolveZerosENulos() throws Exception {
        Usuario usuario = novoUsuario("dashboardzero");
        String auth = bearer(usuario.getId());
        mvc.perform(put("/api/v1/usuarios/me/ciclo-config").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"MENSAL\",\"contagem\":\"CALENDARIO\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/dashboard?ciclos=6").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cicloAtual.totalBruto").value("0.00"))
                .andExpect(jsonPath("$.cicloAtual.comissao").value("0.00"))
                .andExpect(jsonPath("$.cicloAtual.ticketMedio").value("0.00"))
                .andExpect(jsonPath("$.cicloAtual.servicoMaisRentavel").doesNotExist())
                .andExpect(jsonPath("$.cicloAnterior").doesNotExist())
                .andExpect(jsonPath("$.variacao.comissaoPercentual").doesNotExist())
                .andExpect(jsonPath("$.acumulado.totalLancamentos").value(0))
                .andExpect(jsonPath("$.acumulado.clienteTop").doesNotExist())
                .andExpect(jsonPath("$.evolucao.length()").value(6));
    }

    @Test
    void dashboardConsolidaLancamentoAtualEAcumulado() throws Exception {
        Usuario usuario = novoUsuario("dashboard");
        String auth = bearer(usuario.getId());
        mvc.perform(put("/api/v1/usuarios/me/ciclo-config").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"MENSAL\",\"contagem\":\"CALENDARIO\"}"))
                .andExpect(status().isOk());

        String servicoId = id(mvc.perform(post("/api/v1/servicos").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Corte B8\",\"valorSugerido\":\"100.00\"}")
                ).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String clienteId = id(mvc.perform(post("/api/v1/clientes").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Cliente B8\"}")
                ).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        mvc.perform(post("/api/v1/lancamentos").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"servicoId\":\"" + servicoId + "\",\"clienteId\":\"" + clienteId
                                + "\",\"data\":\"" + tempo.hoje()
                                + "\",\"valorBruto\":\"100.00\",\"percentual\":\"40\",\"descontos\":[]}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/dashboard?ciclos=6").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cicloAtual.totalBruto").value("100.00"))
                .andExpect(jsonPath("$.cicloAtual.comissao").value("40.00"))
                .andExpect(jsonPath("$.cicloAtual.descontos").value("0.00"))
                .andExpect(jsonPath("$.cicloAtual.liquido").value("40.00"))
                .andExpect(jsonPath("$.cicloAtual.quantidade").value(1))
                .andExpect(jsonPath("$.cicloAtual.ticketMedio").value("100.00"))
                .andExpect(jsonPath("$.cicloAtual.servicoMaisRentavel.nome").value("Corte B8"))
                .andExpect(jsonPath("$.acumulado.totalLancamentos").value(1))
                .andExpect(jsonPath("$.acumulado.clientesAtivos").value(1))
                .andExpect(jsonPath("$.acumulado.clienteTop.nome").value("Cliente B8"));
    }

    private Usuario novoUsuario(String prefixo) {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        return usuarios.save(new Usuario("Dashboard", prefixo + sufixo,
                prefixo + "-" + sufixo + "@example.com", "senha-hash-teste", null));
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

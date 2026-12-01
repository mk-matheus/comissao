package com.mkmateus.api.relatorio;

import com.mkmateus.api.support.AbstractIntegrationTest;
import com.mkmateus.api.usuario.Usuario;
import com.mkmateus.api.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@AutoConfigureMockMvc
class RelatorioIntegrationTest extends AbstractIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JwtEncoder jwtEncoder;

    @Test
    void construtorRetornaSemDadosEValidacaoNaoAceitaInjecao() throws Exception {
        Usuario usuario = novoUsuario();
        String auth = bearer(usuario.getId());

        mvc.perform(get("/api/v1/relatorios")
                        .param("agrupamento", "SERVICO")
                        .param("metrica", "COMISSAO")
                        .param("ordenarPor", "comissao")
                        .param("direcao", "desc")
                        .param("limite", "10")
                        .header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("construtor"))
                .andExpect(jsonPath("$.linhas").isArray());

        mvc.perform(get("/api/v1/relatorios")
                        .param("agrupamento", "SERVICO;drop table lancamento")
                        .param("metrica", "COMISSAO")
                        .header("Authorization", auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RELATORIO_INVALIDO"));

        mvc.perform(get("/api/v1/relatorios")
                        .param("agrupamento", "SERVICO")
                        .param("metrica", "COMISSAO")
                        .param("direcao", "desc;drop table lancamento")
                        .header("Authorization", auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RELATORIO_INVALIDO"));

        mvc.perform(get("/api/v1/relatorios")
                        .param("agrupamento", "TIPO_DESCONTO")
                        .param("metrica", "COMISSAO")
                        .header("Authorization", auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RELATORIO_INVALIDO"));
    }

    @Test
    void listagemDeClientesIncluiClienteSemLancamento() throws Exception {
        Usuario usuario = novoUsuario();
        String auth = bearer(usuario.getId());

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/clientes")
                        .header("Authorization", auth)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Cliente Relatório\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/relatorios/clientes")
                        .param("ordenarPor", "nome")
                        .param("direcao", "asc")
                        .header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].nome").value("Cliente Relatório"))
                .andExpect(jsonPath("$.conteudo[0].atendimentos").value(0))
                .andExpect(jsonPath("$.conteudo[0].comissao").value("0.00"));
    }

    @Test
    void exportacaoCsvIncluiCabecalhoCacheENomeAscii() throws Exception {
        Usuario usuario = novoUsuario();
        String auth = bearer(usuario.getId());

        mvc.perform(get("/api/v1/relatorios/exportar")
                        .param("formato", "csv")
                        .param("agrupamento", "SERVICO")
                        .param("metrica", "COMISSAO")
                        .header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("attachment; filename=\"relatorio-construtor-")))
                .andExpect(content().contentTypeCompatibleWith(org.springframework.http.MediaType.parseMediaType(
                        "text/csv;charset=UTF-8")));
    }

    private Usuario novoUsuario() {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        return usuarios.save(new Usuario("Relatorio", "rel." + sufixo,
                "relatorio-" + sufixo + "@example.com", "senha-hash-teste", null));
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
}

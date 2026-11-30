package com.mkmateus.api.cadastro;

import com.mkmateus.api.cliente.ClienteRepository;
import com.mkmateus.api.ciclo.ConfiguracaoCicloRepository;
import com.mkmateus.api.common.config.AppProperties;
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
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
class CadastroIntegrationTest extends AbstractIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired AppProperties properties;

    private Usuario novoUsuario(String sufixo) {
        return usuarios.save(new Usuario("Usuário " + sufixo, "u." + sufixo, sufixo + "@example.com", "senha-hash-teste", null));
    }

    private String bearer(UUID userId) {
        var now = java.time.Instant.now();
        var claims = JwtClaimsSet.builder().subject(userId.toString()).issuedAt(now).expiresAt(now.plus(Duration.ofMinutes(10)))
                .id(UUID.randomUUID().toString()).build();
        return "Bearer " + jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    @Test
    void contaServicosTiposDescontoEAtivacaoFuncionam() throws Exception {
        var user = novoUsuario(UUID.randomUUID().toString().substring(0, 8));
        String auth = bearer(user.getId());
        mvc.perform(get("/api/v1/usuarios/me").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(user.getEmail()))
                .andExpect(jsonPath("$.temSenha").value(true)).andExpect(jsonPath("$.temGoogle").value(false));
        mvc.perform(put("/api/v1/usuarios/me").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Nome Atualizado\",\"username\":\"Novo.User\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("novo.user"));
        var service = mvc.perform(post("/api/v1/servicos").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Corte\",\"valorSugerido\":\"75.50\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.ativo").value(true)).andExpect(jsonPath("$.valorSugerido").value("75.50")).andReturn();
        String serviceId = com.jayway.jsonpath.JsonPath.read(service.getResponse().getContentAsString(), "$.id");
        mvc.perform(put("/api/v1/servicos/" + serviceId).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Corte premium\",\"valorSugerido\":\"80.00\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Corte premium"));
        mvc.perform(patch("/api/v1/servicos/" + serviceId + "/ativo").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativo\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(false));
        mvc.perform(post("/api/v1/tipos-desconto").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Material\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.nome").value("Material"));
        mvc.perform(get("/api/v1/servicos?ativo=false&page=0&size=500").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1)).andExpect(jsonPath("$.tamanho").value(50));
    }

    @Test
    void nomesDeClienteSaoNormalizadosComDuplicidadeIncluindoInativos() throws Exception {
        var user = novoUsuario(UUID.randomUUID().toString().substring(0, 8));
        String auth = bearer(user.getId());
        var created = mvc.perform(post("/api/v1/clientes").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Maria das Graças\",\"telefone\":\"+55 (11) 1234-5678\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.nomeNormalizado").value("maria das gracas"))
                .andReturn();
        String id = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        mvc.perform(patch("/api/v1/clientes/" + id + "/ativo").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativo\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(false));
        mvc.perform(post("/api/v1/clientes").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"  MARIA   das gracas \"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CLIENTE_DUPLICADO"))
                .andExpect(jsonPath("$.clienteExistente.id").value(id)).andExpect(jsonPath("$.clienteExistente.ativo").value(false));
        mvc.perform(post("/api/v1/clientes").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Graça Maria\"}"))
                .andExpect(status().isCreated());
        var secondClient = mvc.perform(post("/api/v1/clientes").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Outro Cliente\"}"))
                .andExpect(status().isCreated()).andReturn();
        String secondId = com.jayway.jsonpath.JsonPath.read(secondClient.getResponse().getContentAsString(), "$.id");
        mvc.perform(put("/api/v1/clientes/" + secondId).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Maria das gracas\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CLIENTE_DUPLICADO"));
        mvc.perform(get("/api/v1/clientes?busca=GRACAS").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void recursoEListagensFicamIsoladosEntreUsuarios() throws Exception {
        var owner = novoUsuario(UUID.randomUUID().toString().substring(0, 8));
        var other = novoUsuario(UUID.randomUUID().toString().substring(0, 8));
        String ownerAuth = bearer(owner.getId());
        String otherAuth = bearer(other.getId());
        var created = mvc.perform(post("/api/v1/servicos").header("Authorization", ownerAuth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Somente dono\"}"))
                .andExpect(status().isCreated()).andReturn();
        String id = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        mvc.perform(get("/api/v1/servicos").header("Authorization", otherAuth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(put("/api/v1/servicos/" + id).header("Authorization", otherAuth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Tentativa\"}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RECURSO_NAO_ENCONTRADO"));
        var clientResult = mvc.perform(post("/api/v1/clientes").header("Authorization", ownerAuth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Compartilhado por nome\"}"))
                .andExpect(status().isCreated()).andReturn();
        String clientId = com.jayway.jsonpath.JsonPath.read(clientResult.getResponse().getContentAsString(), "$.id");
        mvc.perform(post("/api/v1/clientes").header("Authorization", otherAuth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Compartilhado por nome\"}"))
                .andExpect(status().isCreated());
        mvc.perform(put("/api/v1/clientes/" + clientId).header("Authorization", otherAuth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Cliente invadido\"}"))
                .andExpect(status().isNotFound());
        var typeResult = mvc.perform(post("/api/v1/tipos-desconto").header("Authorization", ownerAuth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Tipo privado\"}"))
                .andExpect(status().isCreated()).andReturn();
        String typeId = com.jayway.jsonpath.JsonPath.read(typeResult.getResponse().getContentAsString(), "$.id");
        mvc.perform(put("/api/v1/tipos-desconto/" + typeId).header("Authorization", otherAuth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Tentativa\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/tipos-desconto").header("Authorization", otherAuth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void requisicoesConcorrentesNaoCriamClientesDuplicados() throws Exception {
        var user = novoUsuario(UUID.randomUUID().toString().substring(0, 8));
        String auth = bearer(user.getId());
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        String name = "Concorrente " + UUID.randomUUID();
        try {
            var first = pool.submit(() -> criarConcorrente(start, auth, name));
            var second = pool.submit(() -> criarConcorrente(start, auth, name));
            start.countDown();
            int a = first.get(); int b = second.get();
            org.assertj.core.api.Assertions.assertThat(java.util.Set.of(a, b)).containsExactlyInAnyOrder(201, 409);
        } finally { pool.shutdownNow(); }
    }

    private int criarConcorrente(CountDownLatch start, String auth, String name) throws Exception {
        start.await();
        return mvc.perform(post("/api/v1/clientes").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"" + name + "\"}"))
                .andReturn().getResponse().getStatus();
    }

    @Test
    void usernamesDuplicadosSaoRecusadosEIdentidadeSemJwtNaoEUsada() throws Exception {
        var owner = novoUsuario(UUID.randomUUID().toString().substring(0, 8));
        var other = novoUsuario(UUID.randomUUID().toString().substring(0, 8));
        mvc.perform(put("/api/v1/usuarios/me").header("Authorization", bearer(other.getId())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Outro usuário\",\"username\":\"" + owner.getUsername().toUpperCase() + "\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("USERNAME_EM_USO"));
        mvc.perform(get("/api/v1/clientes")).andExpect(status().isUnauthorized());
    }
}

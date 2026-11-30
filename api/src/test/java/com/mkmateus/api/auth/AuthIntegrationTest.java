package com.mkmateus.api.auth;

import com.mkmateus.api.auth.email.EmailSender;
import com.mkmateus.api.support.AbstractIntegrationTest;
import com.mkmateus.api.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class AuthIntegrationTest extends AbstractIntegrationTest {
    @TestConfiguration
    static class EmailCaptureConfiguration {
        @Bean @Primary CapturingEmailSender capturingEmailSender() { return new CapturingEmailSender(); }
    }
    static class CapturingEmailSender implements EmailSender {
        private final LinkedBlockingQueue<SentEmail> emails = new LinkedBlockingQueue<>();
        @Override public void enviarCodigo(String destinatario, String codigo) { emails.add(new SentEmail(destinatario, codigo)); }
        SentEmail next() throws InterruptedException { return emails.poll(5, TimeUnit.SECONDS); }
    }
    record SentEmail(String destinatario, String codigo) { }

    @Autowired MockMvc mvc;
    @Autowired CapturingEmailSender sender;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder passwords;
    @Autowired CodigoVerificacaoRepository codigos;
    @Autowired JdbcTemplate jdbc;

    @Test
    void cadastroVerificacaoELLoginCompletamFluxo() throws Exception {
        String suffix = java.util.UUID.randomUUID().toString().substring(0, 8);
        String username = "b2." + suffix;
        String emailAddress = "b2-" + suffix + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content("{\"nome\":\"João Silva\",\"username\":\"" + username + "\",\"email\":\"" + emailAddress + "\",\"senha\":\"senha-forte-123\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.email").value(emailAddress));
        SentEmail email = sender.next();
        assertThat(email).isNotNull().extracting(SentEmail::destinatario).isEqualTo(emailAddress);
        assertThat(email.codigo()).matches("[0-9]{6}");
        assertThat(usuarios.findByEmail(email.destinatario()).orElseThrow().getSenhaHash()).isNotEqualTo("senha-forte-123");

        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content("{\"identificador\":\"" + emailAddress + "\",\"senha\":\"senha-forte-123\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("EMAIL_NAO_VERIFICADO"));

        mvc.perform(post("/api/v1/auth/verify-email").contentType("application/json")
                        .content("{\"email\":\"" + emailAddress + "\",\"codigo\":\"" + email.codigo() + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty());

        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content("{\"identificador\":\"" + username.toUpperCase(java.util.Locale.ROOT) + "\",\"senha\":\"senha-forte-123\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiraEm").isNotEmpty());
    }

    @Test
    void senhaIncorretaTemMesmoErroParaEmailExistenteENaoExistente() throws Exception {
        String suffix = java.util.UUID.randomUUID().toString().substring(0, 8);
        usuarios.save(new com.mkmateus.api.usuario.Usuario("Conta Teste", "existing." + suffix,
                "existing-" + suffix + "@example.com", passwords.encode("senha-correta"), null));
        for (String identifier : new String[] {"missing-b2@example.com", "existing-" + suffix + "@example.com"}) {
            mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                            .content("{\"identificador\":\"" + identifier + "\",\"senha\":\"incorreta\"}"))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("CREDENCIAIS_INVALIDAS"));
        }
    }

    @Test
    void cincoCodigosIncorretosInvalidamCodigoEContadorPermanecePersistido() throws Exception {
        String suffix = java.util.UUID.randomUUID().toString().substring(0, 8);
        String emailAddress = "wrong-" + suffix + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content("{\"nome\":\"Teste\",\"username\":\"wrong." + suffix + "\",\"email\":\"" + emailAddress + "\",\"senha\":\"senha-forte-123\"}"))
                .andExpect(status().isCreated());
        SentEmail sent = sender.next();
        var user = usuarios.findByEmail(emailAddress).orElseThrow();
        var codeEntity = codigos.findFirstByUsuarioIdAndTipoAndUsadoEmIsNullOrderByCriadoEmDesc(user.getId(), TipoCodigoVerificacao.VERIFICACAO_EMAIL).orElseThrow();
        assertThat(codeEntity.getCodigoHash()).isNotEqualTo(sent.codigo());
        String wrongCode = sent.codigo().equals("999999") ? "999998" : "999999";

        for (int attempt = 1; attempt <= 5; attempt++) {
            mvc.perform(post("/api/v1/auth/verify-email").contentType("application/json")
                            .content("{\"email\":\"" + emailAddress + "\",\"codigo\":\"" + wrongCode + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(attempt == 5 ? "TENTATIVAS_EXCEDIDAS" : "CODIGO_INVALIDO"));
        }
        var persisted = codigos.findFirstByUsuarioIdAndTipoAndUsadoEmIsNullOrderByCriadoEmDesc(user.getId(), TipoCodigoVerificacao.VERIFICACAO_EMAIL);
        assertThat(persisted).isEmpty();
        Integer attempts = jdbc.queryForObject("select tentativas from codigo_verificacao where id = ?", Integer.class, codeEntity.getId());
        assertThat(attempts).isEqualTo(5);
        mvc.perform(post("/api/v1/auth/verify-email").contentType("application/json")
                        .content("{\"email\":\"" + emailAddress + "\",\"codigo\":\"" + sent.codigo() + "\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("CODIGO_INVALIDO"));
    }

    @Test
    void codigoExpiradoEhRecusado() throws Exception {
        String suffix = java.util.UUID.randomUUID().toString().substring(0, 8);
        String emailAddress = "expired-" + suffix + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content("{\"nome\":\"Teste\",\"username\":\"expired." + suffix + "\",\"email\":\"" + emailAddress + "\",\"senha\":\"senha-forte-123\"}"))
                .andExpect(status().isCreated());
        sender.next();
        var user = usuarios.findByEmail(emailAddress).orElseThrow();
        var code = codigos.findFirstByUsuarioIdAndTipoAndUsadoEmIsNullOrderByCriadoEmDesc(user.getId(), TipoCodigoVerificacao.VERIFICACAO_EMAIL).orElseThrow();
        jdbc.update("update codigo_verificacao set expira_em = now() - interval '1 minute' where id = ?", code.getId());
        mvc.perform(post("/api/v1/auth/verify-email").contentType("application/json")
                        .content("{\"email\":\"" + emailAddress + "\",\"codigo\":\"123456\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("CODIGO_EXPIRADO"));
    }

    @Test
    void reenvioRespeitaCooldownEContinuaAceito() throws Exception {
        String suffix = java.util.UUID.randomUUID().toString().substring(0, 8);
        String emailAddress = "resend-" + suffix + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content("{\"nome\":\"Teste\",\"username\":\"resend." + suffix + "\",\"email\":\"" + emailAddress + "\",\"senha\":\"senha-forte-123\"}"))
                .andExpect(status().isCreated());
        sender.next();
        mvc.perform(post("/api/v1/auth/resend-code").contentType("application/json")
                        .content("{\"email\":\"" + emailAddress + "\"}"))
                .andExpect(status().isAccepted());
        assertThat(sender.next()).isNull();
    }
}

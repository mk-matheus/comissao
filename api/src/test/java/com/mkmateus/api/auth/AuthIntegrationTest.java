package com.mkmateus.api.auth;

import com.mkmateus.api.auth.email.EmailSender;
import com.mkmateus.api.support.AbstractIntegrationTest;
import com.mkmateus.api.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.sun.net.httpserver.HttpServer;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.beans.factory.annotation.Qualifier;
import java.net.InetSocketAddress;
import java.util.Date;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class AuthIntegrationTest extends AbstractIntegrationTest {
    private static final RSAKey GOOGLE_KEY = gerarChaveGoogle();
    private static HttpServer jwksServer;

    @DynamicPropertySource
    static void configurarJwksTeste(DynamicPropertyRegistry registry) {
        try {
            jwksServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            byte[] jwks = new JWKSet(GOOGLE_KEY.toPublicJWK()).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            jwksServer.createContext("/certs", exchange -> {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, jwks.length);
                exchange.getResponseBody().write(jwks);
                exchange.close();
            });
            jwksServer.start();
            registry.add("app.google-jwks-uri", () -> "http://127.0.0.1:" + jwksServer.getAddress().getPort() + "/certs");
            registry.add("app.google-client-id", () -> "google-client-test");
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    private static RSAKey gerarChaveGoogle() {
        try { return new RSAKeyGenerator(2048).keyID("google-test-key").generate(); }
        catch (com.nimbusds.jose.JOSEException e) { throw new IllegalStateException(e); }
    }

    private String googleToken(String subject, String email, String name, String issuer, String audience, boolean verified) throws Exception {
        return googleToken(subject, email, name, issuer, audience, verified, new Date(System.currentTimeMillis() + 60_000));
    }

    private String googleToken(String subject, String email, String name, String issuer, String audience,
                               boolean verified, Date expiration) throws Exception {
        Date now = new Date();
        var claims = new JWTClaimsSet.Builder().issuer(issuer).subject(subject).audience(audience)
                .issueTime(now).expirationTime(expiration)
                .claim("email", email).claim("name", name).claim("email_verified", verified).build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(GOOGLE_KEY.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(GOOGLE_KEY));
        return jwt.serialize();
    }

    private String sha256(String value) throws Exception {
        return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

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
    @Autowired AuthRateLimiter rateLimiter;
    @Autowired @Qualifier("googleJwtDecoder") JwtDecoder googleDecoder;

    @BeforeEach void resetRequestLimits() { rateLimiter.reset(); }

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

    @Test
    void refreshRotacionaTokenEReusoRevogaAFamilia() throws Exception {
        String suffix = java.util.UUID.randomUUID().toString().substring(0, 8);
        String emailAddress = "session-" + suffix + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content("{\"nome\":\"Teste\",\"username\":\"session." + suffix + "\",\"email\":\"" + emailAddress + "\",\"senha\":\"senha-forte-123\"}"))
                .andExpect(status().isCreated());
        var verification = sender.next();
        var login = mvc.perform(post("/api/v1/auth/verify-email").contentType("application/json")
                        .content("{\"email\":\"" + emailAddress + "\",\"codigo\":\"" + verification.codigo() + "\"}"))
                .andExpect(status().isOk()).andReturn();
        var oldCookie = login.getResponse().getCookie("refresh_token");
        assertThat(oldCookie).isNotNull();
        assertThat(oldCookie.isHttpOnly()).isTrue();
        assertThat(oldCookie.getPath()).isEqualTo("/api/v1/auth");
        assertThat(login.getResponse().getHeader("Set-Cookie")).contains("SameSite=Strict");
        var rotated = mvc.perform(post("/api/v1/auth/refresh").cookie(oldCookie))
                .andExpect(status().isOk()).andReturn();
        var newCookie = rotated.getResponse().getCookie("refresh_token");
        assertThat(newCookie).isNotNull().isNotEqualTo(oldCookie);
        mvc.perform(post("/api/v1/auth/refresh").cookie(oldCookie))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("SESSAO_INVALIDA"));
        mvc.perform(post("/api/v1/auth/refresh").cookie(newCookie))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("SESSAO_INVALIDA"));
    }

    @Test
    void recuperacaoRespondeSemEnumerarEmailERedefineSenhaRevogandoSessoes() throws Exception {
        mvc.perform(post("/api/v1/auth/forgot-password").contentType("application/json")
                        .content("{\"email\":\"unknown-" + java.util.UUID.randomUUID() + "@example.com\"}"))
                .andExpect(status().isAccepted());
        String suffix = java.util.UUID.randomUUID().toString().substring(0, 8);
        String emailAddress = "reset-" + suffix + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content("{\"nome\":\"Teste\",\"username\":\"reset." + suffix + "\",\"email\":\"" + emailAddress + "\",\"senha\":\"senha-forte-123\"}"))
                .andExpect(status().isCreated());
        var verification = sender.next();
        var loggedIn = mvc.perform(post("/api/v1/auth/verify-email").contentType("application/json")
                        .content("{\"email\":\"" + emailAddress + "\",\"codigo\":\"" + verification.codigo() + "\"}"))
                .andExpect(status().isOk()).andReturn();
        var activeCookie = loggedIn.getResponse().getCookie("refresh_token");
        mvc.perform(post("/api/v1/auth/forgot-password").contentType("application/json")
                        .content("{\"email\":\"" + emailAddress + "\"}"))
                .andExpect(status().isAccepted());
        var recovery = sender.next();
        assertThat(recovery.codigo()).matches("[0-9]{6}");
        mvc.perform(post("/api/v1/auth/reset-password").contentType("application/json")
                        .content("{\"email\":\"" + emailAddress + "\",\"codigo\":\"" + recovery.codigo() + "\",\"novaSenha\":\"outra-senha-forte\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/refresh").cookie(activeCookie))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("SESSAO_INVALIDA"));
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content("{\"identificador\":\"" + emailAddress + "\",\"senha\":\"outra-senha-forte\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void logoutRevogaRefreshEExpiraCookies() throws Exception {
        String suffix = java.util.UUID.randomUUID().toString().substring(0, 8);
        String emailAddress = "logout-" + suffix + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content("{\"nome\":\"Teste\",\"username\":\"logout." + suffix + "\",\"email\":\"" + emailAddress + "\",\"senha\":\"senha-forte-123\"}"))
                .andExpect(status().isCreated());
        var verification = sender.next();
        var loggedIn = mvc.perform(post("/api/v1/auth/verify-email").contentType("application/json")
                        .content("{\"email\":\"" + emailAddress + "\",\"codigo\":\"" + verification.codigo() + "\"}"))
                .andExpect(status().isOk()).andReturn();
        var refresh = loggedIn.getResponse().getCookie("refresh_token");
        mvc.perform(post("/api/v1/auth/logout").cookie(refresh)).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/refresh").cookie(refresh))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("SESSAO_INVALIDA"));
    }

    @Test
    void tokenGoogleMalformadoEhRecusado() throws Exception {
        mvc.perform(post("/api/v1/auth/google").contentType("application/json")
                        .content("{\"idToken\":\"not.a.valid.jwt\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("TOKEN_GOOGLE_INVALIDO"));
    }

    @Test
    void googleValidoCriaUsuarioEEmiteSessao() throws Exception {
        String email = "google-" + java.util.UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String token = googleToken("google-subject-" + java.util.UUID.randomUUID(), email, "João Google",
                "https://accounts.google.com", "google-client-test", true);
        mvc.perform(post("/api/v1/auth/google").contentType("application/json").content("{\"idToken\":\"" + token + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.novoUsuario").value(true))
                .andExpect(jsonPath("$.cicloConfigurado").value(false));
        var user = usuarios.findByEmail(email).orElseThrow();
        assertThat(user.isEmailVerificado()).isTrue();
        assertThat(user.getGoogleId()).startsWith("google-subject-");
        assertThat(user.getSenhaHash()).isNull();
    }

    @Test
    void googleVinculaEmailLocalNaoVerificadoEDescartaSenha() throws Exception {
        String suffix = java.util.UUID.randomUUID().toString().substring(0, 8);
        String email = "link-" + suffix + "@example.com";
        var local = usuarios.save(new com.mkmateus.api.usuario.Usuario("Conta Local", "link." + suffix, email,
                passwords.encode("senha-local-nao-verificada"), null));
        String token = googleToken("google-link-" + suffix, email, "Conta Google",
                "accounts.google.com", "google-client-test", true);
        assertThat(googleDecoder.decode(token).getIssuer().toString()).isEqualTo("https://accounts.google.com");
        mvc.perform(post("/api/v1/auth/google").contentType("application/json").content("{\"idToken\":\"" + token + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.novoUsuario").value(false));
        var linked = usuarios.findById(local.getId()).orElseThrow();
        assertThat(linked.isEmailVerificado()).isTrue();
        assertThat(linked.getGoogleId()).isEqualTo("google-link-" + suffix);
        assertThat(linked.getSenhaHash()).isNull();
    }

    @Test
    void googleRejeitaAudienceIssuerEEmailNaoVerificado() throws Exception {
        for (String token : new String[] {
                googleToken("bad-aud", "bad-aud@example.com", "Teste", "https://accounts.google.com", "wrong-client", true),
                googleToken("bad-iss", "bad-iss@example.com", "Teste", "https://attacker.example", "google-client-test", true),
                googleToken("unverified", "unverified@example.com", "Teste", "https://accounts.google.com", "google-client-test", false),
                googleToken("expired", "expired-google@example.com", "Teste", "https://accounts.google.com", "google-client-test", true,
                        new Date(System.currentTimeMillis() - 60_000))}) {
            mvc.perform(post("/api/v1/auth/google").contentType("application/json").content("{\"idToken\":\"" + token + "\"}"))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("TOKEN_GOOGLE_INVALIDO"));
        }
    }

    @Test
    void refreshExpiradoEOriginNaoPermitidaSaoRecusados() throws Exception {
        String suffix = java.util.UUID.randomUUID().toString().substring(0, 8);
        String email = "origin-" + suffix + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content("{\"nome\":\"Teste\",\"username\":\"origin." + suffix + "\",\"email\":\"" + email + "\",\"senha\":\"senha-forte-123\"}"))
                .andExpect(status().isCreated());
        var code = sender.next();
        var response = mvc.perform(post("/api/v1/auth/verify-email").contentType("application/json")
                        .content("{\"email\":\"" + email + "\",\"codigo\":\"" + code.codigo() + "\"}"))
                .andExpect(status().isOk()).andReturn();
        var cookie = response.getResponse().getCookie("refresh_token");
        mvc.perform(post("/api/v1/auth/refresh").cookie(cookie).header("Origin", "https://attacker.example"))
                .andExpect(status().isForbidden());
        jdbc.update("update refresh_token set expira_em = now() - interval '1 minute' where token_hash = ?",
                sha256(cookie.getValue()));
        mvc.perform(post("/api/v1/auth/refresh").cookie(cookie))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("SESSAO_INVALIDA"));
    }
}

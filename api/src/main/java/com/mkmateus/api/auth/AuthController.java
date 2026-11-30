package com.mkmateus.api.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.Duration;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseCookie;
import org.springframework.web.server.ResponseStatusException;
import com.mkmateus.api.common.config.AppProperties;
import jakarta.servlet.http.Cookie;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService service;
    private final AuthRateLimiter limiter;
    private final AppProperties props;
    public AuthController(AuthService service, AuthRateLimiter limiter, AppProperties props) { this.service = service; this.limiter = limiter; this.props = props; }

    @PostMapping("/register")
    ResponseEntity<AuthDtos.EmailResponse> register(@Valid @RequestBody AuthDtos.Cadastro request, HttpServletRequest http) {
        limiter.check(http, "register", "", 5, Duration.ofHours(1));
        service.cadastrar(request); return ResponseEntity.status(HttpStatus.CREATED).body(new AuthDtos.EmailResponse(request.email().toLowerCase(java.util.Locale.ROOT)));
    }
    @PostMapping("/verify-email")
    ResponseEntity<AuthDtos.Token> verify(@Valid @RequestBody AuthDtos.Verificacao request, HttpServletRequest http) {
        limiter.check(http, "verify", request.email().toLowerCase(java.util.Locale.ROOT), 10, Duration.ofMinutes(15));
        return respostaSessao(service.verificar(request));
    }
    @PostMapping("/resend-code")
    ResponseEntity<Void> resend(@Valid @RequestBody AuthDtos.EmailRequest request, HttpServletRequest http) {
        limiter.check(http, "resend", request.email().toLowerCase(java.util.Locale.ROOT), 5, Duration.ofHours(1));
        service.reenviar(request); return ResponseEntity.accepted().build();
    }
    @PostMapping("/login")
    ResponseEntity<AuthDtos.Token> login(@Valid @RequestBody AuthDtos.Login request, HttpServletRequest http) {
        String ident = request.identificador().toLowerCase(java.util.Locale.ROOT);
        limiter.check(http, "login-ip", "", 10, Duration.ofMinutes(1));
        limiter.check(http, "login-ident", ident, 10, Duration.ofMinutes(1));
        return respostaSessao(service.login(request));
    }

    @PostMapping("/refresh")
    ResponseEntity<AuthDtos.Token> refresh(@CookieValue(name = "refresh_token", required = false) String refresh,
                                            HttpServletRequest request) {
        validarOrigin(request);
        if (refresh == null) throw new com.mkmateus.api.common.erro.ApiException(com.mkmateus.api.common.erro.ErrorCode.SESSAO_INVALIDA);
        return respostaSessao(service.refresh(refresh));
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@CookieValue(name = "refresh_token", required = false) String refresh) {
        service.logout(refresh);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("refresh_token", "", "/api/v1/auth", true, 0).toString())
                .header(HttpHeaders.SET_COOKIE, cookie("sessao_ativa", "", "/", false, 0).toString()).build();
    }

    @PostMapping("/forgot-password")
    ResponseEntity<Void> forgotPassword(@Valid @RequestBody AuthDtos.RecuperarSenha body) {
        service.forgotPassword(body); return ResponseEntity.accepted().build();
    }

    @PostMapping("/reset-password")
    ResponseEntity<Void> resetPassword(@Valid @RequestBody AuthDtos.RedefinirSenha body) {
        service.resetPassword(body); return ResponseEntity.noContent().build();
    }

    @PostMapping("/google")
    ResponseEntity<Map<String, Object>> google(@Valid @RequestBody AuthDtos.Google body) {
        AuthService.GoogleResult result = service.google(body.idToken());
        AuthService.Sessao sessao = result.sessao();
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie("refresh_token", sessao.refreshToken(), "/api/v1/auth", true, 30 * 24 * 3600).toString())
                .header(HttpHeaders.SET_COOKIE, cookie("sessao_ativa", "1", "/", false, 30 * 24 * 3600).toString())
                .body(Map.of("accessToken", sessao.token().accessToken(), "expiraEm", sessao.token().expiraEm(),
                        "novoUsuario", result.novoUsuario(), "cicloConfigurado", result.cicloConfigurado()));
    }

    private ResponseEntity<AuthDtos.Token> respostaSessao(AuthService.Sessao sessao) {
        long maxAge = Math.max(0, Duration.between(java.time.Instant.now(), sessao.refreshExpiraEm()).toSeconds());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie("refresh_token", sessao.refreshToken(), "/api/v1/auth", true, maxAge).toString())
                .header(HttpHeaders.SET_COOKIE, cookie("sessao_ativa", "1", "/", false, maxAge).toString()).body(sessao.token());
    }

    private ResponseCookie cookie(String name, String value, String path, boolean httpOnly, long age) {
        var builder = ResponseCookie.from(name, value).httpOnly(httpOnly).secure(props.authCookieSecure())
                .sameSite("Strict").path(path).maxAge(Duration.ofSeconds(age));
        return builder.build();
    }

    private void validarOrigin(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if (origin != null && !props.corsOrigins().contains(origin)) {
            throw new com.mkmateus.api.common.erro.ApiException(com.mkmateus.api.common.erro.ErrorCode.ACESSO_NEGADO);
        }
    }
    @GetMapping("/username/disponivel")
    AuthDtos.Disponibilidade disponivel(@RequestParam String valor) { return new AuthDtos.Disponibilidade(service.usernameDisponivel(valor)); }
    @GetMapping("/username/sugestao")
    Map<String, String> sugestao(@RequestParam String nome) { return Map.of("username", service.sugerir(nome)); }
}

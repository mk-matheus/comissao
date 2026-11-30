package com.mkmateus.api.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService service;
    private final AuthRateLimiter limiter;
    public AuthController(AuthService service, AuthRateLimiter limiter) { this.service = service; this.limiter = limiter; }

    @PostMapping("/register")
    ResponseEntity<AuthDtos.EmailResponse> register(@Valid @RequestBody AuthDtos.Cadastro request, HttpServletRequest http) {
        limiter.check(http, "register", "", 5, Duration.ofHours(1));
        service.cadastrar(request); return ResponseEntity.status(HttpStatus.CREATED).body(new AuthDtos.EmailResponse(request.email().toLowerCase(java.util.Locale.ROOT)));
    }
    @PostMapping("/verify-email")
    AuthDtos.Token verify(@Valid @RequestBody AuthDtos.Verificacao request, HttpServletRequest http) {
        limiter.check(http, "verify", request.email().toLowerCase(java.util.Locale.ROOT), 10, Duration.ofMinutes(15));
        return service.verificar(request);
    }
    @PostMapping("/resend-code")
    ResponseEntity<Void> resend(@Valid @RequestBody AuthDtos.EmailRequest request, HttpServletRequest http) {
        limiter.check(http, "resend", request.email().toLowerCase(java.util.Locale.ROOT), 5, Duration.ofHours(1));
        service.reenviar(request); return ResponseEntity.accepted().build();
    }
    @PostMapping("/login")
    AuthDtos.Token login(@Valid @RequestBody AuthDtos.Login request, HttpServletRequest http) {
        String ident = request.identificador().toLowerCase(java.util.Locale.ROOT);
        limiter.check(http, "login-ip", "", 10, Duration.ofMinutes(1));
        limiter.check(http, "login-ident", ident, 10, Duration.ofMinutes(1));
        return service.login(request);
    }
    @GetMapping("/username/disponivel")
    AuthDtos.Disponibilidade disponivel(@RequestParam String valor) { return new AuthDtos.Disponibilidade(service.usernameDisponivel(valor)); }
    @GetMapping("/username/sugestao")
    Map<String, String> sugestao(@RequestParam String nome) { return Map.of("username", service.sugerir(nome)); }
}

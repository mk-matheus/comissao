package com.mkmateus.api.auth;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.Duration;

@Component
public class CodigoVerificacaoCleanup {
    private final CodigoVerificacaoRepository repository;
    public CodigoVerificacaoCleanup(CodigoVerificacaoRepository repository) { this.repository = repository; }

    @Scheduled(cron = "0 15 3 * * *", zone = "UTC")
    @Transactional
    public void limparExpirados() { repository.deleteByExpiraEmBefore(Instant.now().minus(Duration.ofDays(7))); }
}

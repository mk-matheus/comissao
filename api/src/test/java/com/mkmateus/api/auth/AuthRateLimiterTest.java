package com.mkmateus.api.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthRateLimiterTest {
    @Test
    void blocksRequestBeyondConfiguredLimit() {
        var limiter = new AuthRateLimiter();
        var request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("192.0.2.1");
        for (int i = 0; i < 2; i++) limiter.check(request, "test", "key", 2, Duration.ofMinutes(1));
        assertThrows(AuthRateLimiter.LimiteExcedidoException.class,
                () -> limiter.check(request, "test", "key", 2, Duration.ofMinutes(1)));
    }
}

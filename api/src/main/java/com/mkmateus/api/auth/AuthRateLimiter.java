package com.mkmateus.api.auth;

import com.mkmateus.api.common.erro.ApiException;
import com.mkmateus.api.common.erro.ErrorCode;
import org.springframework.stereotype.Component;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuthRateLimiter {
    private record Bucket(int count, Instant inicio) { }
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    void reset() { buckets.clear(); }
    public void check(HttpServletRequest request, String category, String key, int max, Duration window) {
        String ip = request.getRemoteAddr();
        String bucketKey = category + ":" + ip + ":" + key;
        Instant now = Instant.now();
        Bucket updated = buckets.compute(bucketKey, (ignored, old) -> old == null || !now.isBefore(old.inicio().plus(window))
                ? new Bucket(1, now) : new Bucket(old.count() + 1, old.inicio()));
        if (updated.count() > max) {
            long seconds = Math.max(1, Duration.between(now, updated.inicio().plus(window)).toSeconds());
            throw new LimiteExcedidoException(seconds);
        }
    }

    public static class LimiteExcedidoException extends ApiException {
        private final long retryAfter;
        LimiteExcedidoException(long retryAfter) { super(ErrorCode.LIMITE_EXCEDIDO); this.retryAfter = retryAfter; }
        public long retryAfter() { return retryAfter; }
    }
}

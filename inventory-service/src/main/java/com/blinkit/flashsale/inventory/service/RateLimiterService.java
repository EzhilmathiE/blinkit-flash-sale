
package com.blinkit.flashsale.inventory.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * Distributed token-bucket rate limiter backed by Redis (atomic Lua).
 * Used for load shedding on hot endpoints.
 */
@Service
public class RateLimiterService {

    private static final Logger log = LoggerFactory.getLogger(RateLimiterService.class);

    private static final String LUA =
            "local key = KEYS[1] " +
            "local rate = tonumber(ARGV[1]) " +
            "local burst = tonumber(ARGV[2]) " +
            "local now = tonumber(ARGV[3]) " +
            "local ttl = tonumber(ARGV[4]) " +
            "local data = redis.call('HMGET', key, 'tokens', 'ts') " +
            "local tokens = tonumber(data[1]) " +
            "local ts = tonumber(data[2]) " +
            "if tokens == nil then tokens = burst end " +
            "if ts == nil then ts = now end " +
            "local elapsed = math.max(0, now - ts) " +
            "tokens = math.min(burst, tokens + elapsed * rate / 1000.0) " +
            "local allowed = 0 " +
            "local retry = 0 " +
            "if tokens >= 1 then " +
            "  tokens = tokens - 1 " +
            "  allowed = 1 " +
            "else " +
            "  retry = math.ceil((1 - tokens) * 1000.0 / rate) " +
            "end " +
            "redis.call('HSET', key, 'tokens', tokens, 'ts', now) " +
            "redis.call('PEXPIRE', key, ttl) " +
            "return {allowed, retry} ";

    private final StringRedisTemplate redis;
    private final DefaultRedisScript<List> script;

    @Value("${rate-limit.reserve.enabled:true}")
    private boolean enabled;

    @Value("${rate-limit.reserve.permits-per-second:5000}")
    private double permitsPerSecond;

    @Value("${rate-limit.reserve.burst:2000}")
    private int burst;

    public RateLimiterService(StringRedisTemplate redis) {
        this.redis = redis;
        this.script = new DefaultRedisScript<>(LUA, List.class);
    }

    /**
     * @return 0 if allowed, else seconds to wait before retrying.
     */
    public long tryAcquire(String key) {
        if (!enabled) {
            return 0L;
        }
        try {
            long now = System.currentTimeMillis();
            long ttlMs = Math.max(2000L, (long) (burst / permitsPerSecond * 1000.0) * 2);
            List<?> res = redis.execute(
                    script,
                    Collections.singletonList("rl:" + key),
                    String.valueOf(permitsPerSecond),
                    String.valueOf(burst),
                    String.valueOf(now),
                    String.valueOf(ttlMs));
            if (res == null || res.size() < 2) {
                return 0L;
            }
            long allowed = ((Number) res.get(0)).longValue();
            if (allowed == 1L) {
                return 0L;
            }
            long retryMs = ((Number) res.get(1)).longValue();
            return Math.max(1L, (retryMs + 999L) / 1000L);
        } catch (Exception e) {
            // Fail-open: never let rate limiter outage break the sale path.
            log.warn("rate limiter error, failing open: {}", e.getMessage());
            return 0L;
        }
    }
}
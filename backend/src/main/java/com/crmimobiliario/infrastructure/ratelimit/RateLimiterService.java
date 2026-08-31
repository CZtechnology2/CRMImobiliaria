package com.crmimobiliario.infrastructure.ratelimit;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Janela fixa de rate limit (INCR + EXPIRE) sobre Redis, com fallback em
 * memória local quando o Redis está fora do ar — mesmo padrão usado pelo
 * DeskcommCRM (ver spec da tarefa), preferido ao bucket4j-redis para não
 * introduzir uma dependência nova de compatibilidade incerta com Spring Boot
 * 4.1/Jackson 3 nesta fase do projeto.
 *
 * Fallback: qualquer exceção na chamada ao Redis (indisponibilidade, timeout)
 * degrada para um contador local por chave, isolado por instância do backend
 * (não é compartilhado entre réplicas) — aceitável porque o objetivo aqui é
 * "a aplicação continua respondendo", não uma contagem perfeita durante a
 * falha. Loga um aviso, no máximo 1x a cada 30s, para não inundar o log
 * quando o Redis fica indisponível por muito tempo.
 */
@Service
@Slf4j
public class RateLimiterService {

    private static final String KEY_PREFIX = "ratelimit:";
    private static final Duration WARN_LOG_THROTTLE = Duration.ofSeconds(30);

    private final StringRedisTemplate redisTemplate;
    private final ConcurrentHashMap<String, InMemoryWindow> localWindows = new ConcurrentHashMap<>();
    private volatile Instant lastRedisWarnAt = Instant.EPOCH;

    @Value("${app.rate-limit.enabled:true}")
    private boolean enabled;

    public RateLimiterService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /** Atalho para {@link #tryConsume(String, int, int, Duration)} consumindo 1 unidade — o caso comum (1 requisição = 1 unidade de cota). */
    public RateLimitResult tryConsume(String key, int limit, Duration window) {
        return tryConsume(key, 1, limit, window);
    }

    /**
     * @param amount quanto desta chamada consome da cota — normalmente 1
     *               (uma requisição), mas permite cotas de "volume" (ex.:
     *               quantidade de destinatários de uma campanha) usando a
     *               mesma janela fixa.
     */
    public RateLimitResult tryConsume(String key, int amount, int limit, Duration window) {
        if (!enabled) {
            return RateLimitResult.allowedUnlimited();
        }
        try {
            return consumeRedis(key, amount, limit, window);
        } catch (Exception ex) {
            warnRedisDown(ex);
            return consumeInMemory(key, amount, limit, window);
        }
    }

    private RateLimitResult consumeRedis(String key, int amount, int limit, Duration window) {
        String redisKey = KEY_PREFIX + key;
        Long count = redisTemplate.opsForValue().increment(redisKey, amount);
        if (count == null) {
            throw new IllegalStateException("INCRBY sem retorno para " + redisKey);
        }
        if (count == amount) {
            // Só quem de fato criou a chave nesta janela (valor anterior era
            // zero/inexistente) precisa armar o TTL — ver javadoc da classe
            // sobre a corrida entre INCRBY concorrentes ser segura aqui.
            redisTemplate.expire(redisKey, window);
        }
        Long ttl = redisTemplate.getExpire(redisKey, TimeUnit.SECONDS);
        long retryAfter = ttl != null && ttl > 0 ? ttl : window.toSeconds();
        return new RateLimitResult(count <= limit, Math.max(0, limit - count), retryAfter);
    }

    private RateLimitResult consumeInMemory(String key, int amount, int limit, Duration window) {
        Instant now = Instant.now();
        InMemoryWindow updated = localWindows.compute(key, (k, existing) ->
                (existing == null || now.isAfter(existing.resetAt()))
                        ? new InMemoryWindow(amount, now.plus(window))
                        : new InMemoryWindow(existing.count() + amount, existing.resetAt()));
        long retryAfter = Math.max(0, Duration.between(now, updated.resetAt()).toSeconds());
        return new RateLimitResult(updated.count() <= limit, Math.max(0, limit - updated.count()), retryAfter);
    }

    private void warnRedisDown(Exception ex) {
        Instant now = Instant.now();
        if (Duration.between(lastRedisWarnAt, now).compareTo(WARN_LOG_THROTTLE) >= 0) {
            lastRedisWarnAt = now;
            log.warn("Redis indisponível para rate limit — usando fallback em memória local "
                    + "(este aviso é repetido no máximo 1x a cada 30s): {}", ex.toString());
        }
    }

    /** Evita crescimento ilimitado do mapa local durante uma indisponibilidade longa do Redis. */
    @Scheduled(fixedDelay = 5 * 60 * 1000)
    void cleanupExpiredLocalWindows() {
        Instant now = Instant.now();
        localWindows.entrySet().removeIf(entry -> now.isAfter(entry.getValue().resetAt()));
    }

    private record InMemoryWindow(long count, Instant resetAt) {
    }
}

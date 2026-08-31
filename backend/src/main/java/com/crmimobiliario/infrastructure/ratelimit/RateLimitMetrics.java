package com.crmimobiliario.infrastructure.ratelimit;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Contador de requisições bloqueadas por rate limit, por regra — exposto em
 * {@code /actuator/metrics/rate_limit.rejections} (tag {@code rule}). Ver
 * {@code management.endpoints.web.exposure.include} em application.yml.
 */
@Component
@RequiredArgsConstructor
public class RateLimitMetrics {

    private final MeterRegistry meterRegistry;

    public void recordRejection(String rule) {
        Counter.builder("rate_limit.rejections")
                .description("Quantidade de requisições bloqueadas por rate limit, por regra")
                .tag("rule", rule)
                .register(meterRegistry)
                .increment();
    }
}

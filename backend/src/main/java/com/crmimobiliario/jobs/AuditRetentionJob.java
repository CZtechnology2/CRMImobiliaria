package com.crmimobiliario.jobs;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Expurga registros de auditoria acima da retenção configurada
 * ({@code app.audit.retention-months}, default 24). Roda de madrugada e chama
 * {@code fn_expurgar_auditoria_vencida} (SECURITY DEFINER — a aplicação não
 * tem DELETE em audit_log) em lotes, até esgotar o vencido.
 *
 * A função tem um piso interno de 90 dias: nem uma config errada apaga rastro
 * recente. Não roda por tenant — o expurgo é global, pela ponta mais velha.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AuditRetentionJob {

    private static final int BATCH = 5_000;
    private static final int MAX_BATCHES = 200; // teto de segurança: 1M linhas/noite

    private final JdbcTemplate jdbcTemplate;

    @Value("${app.audit.retention-months:24}")
    private int retentionMonths;

    @Scheduled(cron = "${app.audit.retention-cron:0 30 3 * * *}", zone = "UTC")
    public void run() {
        int retentionDays = Math.max(retentionMonths, 1) * 30;
        long totalDeleted = 0;
        for (int batch = 0; batch < MAX_BATCHES; batch++) {
            Integer deleted = jdbcTemplate.queryForObject(
                    "SELECT fn_expurgar_auditoria_vencida(?, ?)", Integer.class, retentionDays, BATCH);
            int n = deleted == null ? 0 : deleted;
            totalDeleted += n;
            if (n < BATCH) {
                break;
            }
        }
        if (totalDeleted > 0) {
            log.info("Auditoria: expurgadas {} linhas acima de {} meses de retenção", totalDeleted, retentionMonths);
        }
    }
}

package com.crmimobiliario.application.audit;

import com.crmimobiliario.domain.audit.AuditAction;
import com.crmimobiliario.domain.audit.AuditLog;
import com.crmimobiliario.infrastructure.persistence.AuditLogJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.security.RequestContext;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/**
 * Escreve a trilha de auditoria. Uma chamada por mutação nas entidades
 * sensíveis, ao lado das chamadas de {@code logActivity(...)} já existentes.
 *
 * Contrato (ver docs/PLAN-auditoria.md §3):
 * <ul>
 *   <li><b>mesma transação</b> do negócio — se o negócio faz rollback, a linha
 *       de auditoria some junto (correto: nenhuma mutação aconteceu). Isso
 *       torna "1 linha por mutação" uma invariante do banco, não uma torcida;</li>
 *   <li><b>fail-safe na construção do payload</b> — erro no diff/serialização
 *       degrada para um payload mínimo, nunca derruba o negócio;</li>
 *   <li><b>fail-closed na linha</b> — se o INSERT falha, a exceção sobe e leva
 *       a mutação junto (atomicidade).</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditService {

    static final int SUMMARY_MAX = 500;
    static final int RESOURCE_TYPE_MAX = 40;

    private final AuditLogJpaRepository auditLogRepository;
    private final DiffCalculator diffCalculator;
    private final ObjectMapper objectMapper;

    /** Ator = usuário autenticado da requisição, ou {@code SYSTEM} se não houver. */
    public void record(AuditAction action, UUID resourceId, String summary, Object before, Object after) {
        record(action, action.defaultResourceType(), resourceId, summary, before, after, null, null);
    }

    /** Para consumidores/jobs sem usuário autenticado: passa o papel do ator ({@code WEBHOOK}, {@code AUTOMATION}, {@code SYSTEM}). */
    public void recordSystem(String systemActorRole, AuditAction action, UUID resourceId, String summary,
                             Object before, Object after) {
        record(action, action.defaultResourceType(), resourceId, summary, before, after, null, systemActorRole);
    }

    public void record(AuditAction action, String resourceType, UUID resourceId, String summary,
                       Object before, Object after, Map<String, Object> metadata, String systemActorRole) {
        UUID tenantId = TenantContext.get();
        if (tenantId == null) {
            // A política de INSERT de audit_log (V19) exige tenant no contexto —
            // e nenhuma mutação auditada nesta fase é alcançável sem tenant.
            // Se cair aqui, é bug de fiação: registra alto e NÃO bloqueia o negócio.
            log.warn("Auditoria ignorada [{}]: sem TenantContext (resource {})", action.code(), resourceId);
            return;
        }

        AuditLog row = new AuditLog();
        row.setTenantId(tenantId);
        row.setAction(action.code());
        row.setResourceType(truncate(resourceType != null ? resourceType : action.defaultResourceType(), RESOURCE_TYPE_MAX));
        row.setResourceId(resourceId);
        row.setSummary(truncate(summary != null ? summary : action.code(), SUMMARY_MAX));
        row.setRequestId(RequestContext.requestId());
        row.setIp(RequestContext.ip());
        row.setUserAgent(RequestContext.userAgent());
        applyActor(row, systemActorRole);
        applyPayload(row, action, before, after, metadata);

        auditLogRepository.save(row); // fail-closed: exceção aqui aborta a transação do negócio
    }

    private void applyActor(AuditLog row, String systemActorRole) {
        AuthenticatedUser actor = currentActor();
        if (actor != null) {
            row.setActorUserId(actor.userId());
            row.setActorRole(truncate(actor.role(), 30));
            row.setActingAsPlatformAdmin("PLATFORM_ADMIN".equals(actor.role()));
        } else {
            row.setActorRole(truncate(systemActorRole != null ? systemActorRole : "SYSTEM", 30));
        }
    }

    private void applyPayload(AuditLog row, AuditAction action, Object before, Object after, Map<String, Object> metadata) {
        try {
            DiffCalculator.DiffResult diff = diffCalculator.diff(before, after);
            row.setBefore(diff.before() == null ? null : objectMapper.writeValueAsString(diff.before()));
            row.setAfter(diff.after() == null ? null : objectMapper.writeValueAsString(diff.after()));
            if (metadata != null && !metadata.isEmpty()) {
                row.setMetadata(objectMapper.writeValueAsString(metadata));
            }
        } catch (RuntimeException ex) {
            log.warn("Auditoria [{}]: falha ao montar before/after, gravando payload mínimo", action.code(), ex);
            row.setBefore(null);
            row.setAfter(null);
            row.setMetadata("{\"_error\":\"diff_failed\"}");
        }
    }

    private static AuthenticatedUser currentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        return null;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}

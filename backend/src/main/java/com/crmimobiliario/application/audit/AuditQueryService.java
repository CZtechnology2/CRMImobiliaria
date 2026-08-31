package com.crmimobiliario.application.audit;

import com.crmimobiliario.domain.audit.AuditAction;
import com.crmimobiliario.domain.audit.AuditLog;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.infrastructure.persistence.AuditLogJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuditQueryService {

    private static final int MAX_LIMIT = 200;
    private static final int DEFAULT_LIMIT = 50;

    private final AuditLogJpaRepository auditLogRepository;
    private final UserJpaRepository userJpaRepository;
    private final ObjectMapper objectMapper;

    public record Filters(UUID actorUserId, String resourceType, UUID resourceId, String action,
                          String requestId, Instant from, Instant to, String cursor, Integer limit) {
    }

    /**
     * Consulta do tenant. Roda com o {@link TenantContext} da requisição, então
     * a RLS já restringe ao tenant do ator — o filtro por tenant aqui é
     * defensivo/explícito.
     */
    @Transactional(readOnly = true)
    public AuditPage query(Filters filters) {
        return query(filters, TenantContext.get());
    }

    /** Consulta de plataforma: {@code tenantId} nulo = todos os tenants (RLS já libera com contexto vazio). */
    @Transactional(readOnly = true)
    public AuditPage queryPlatform(Filters filters, UUID tenantId) {
        return query(filters, tenantId);
    }

    private AuditPage query(Filters filters, UUID tenantScope) {
        int limit = clampLimit(filters.limit());
        Cursor cursor = Cursor.decode(filters.cursor());

        Specification<AuditLog> spec = (root, cq, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (tenantScope != null) {
                p.add(cb.equal(root.get("tenantId"), tenantScope));
            }
            if (filters.actorUserId() != null) {
                p.add(cb.equal(root.get("actorUserId"), filters.actorUserId()));
            }
            if (filters.resourceType() != null && !filters.resourceType().isBlank()) {
                p.add(cb.equal(root.get("resourceType"), filters.resourceType()));
            }
            if (filters.resourceId() != null) {
                p.add(cb.equal(root.get("resourceId"), filters.resourceId()));
            }
            if (filters.action() != null && !filters.action().isBlank()) {
                p.add(cb.equal(root.get("action"), filters.action()));
            }
            if (filters.requestId() != null && !filters.requestId().isBlank()) {
                p.add(cb.equal(root.get("requestId"), filters.requestId()));
            }
            if (filters.from() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filters.from()));
            }
            if (filters.to() != null) {
                p.add(cb.lessThan(root.get("createdAt"), filters.to()));
            }
            if (cursor != null) {
                // keyset: (created_at, id) < (cursor.ts, cursor.id) na ordem DESC
                p.add(cb.or(
                        cb.lessThan(root.get("createdAt"), cursor.ts()),
                        cb.and(cb.equal(root.get("createdAt"), cursor.ts()),
                                cb.lessThan(root.get("id"), cursor.id()))));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };

        Sort sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        List<AuditLog> rows = auditLogRepository.findAll(spec, PageRequest.of(0, limit + 1, sort)).getContent();

        boolean hasMore = rows.size() > limit;
        List<AuditLog> pageRows = hasMore ? rows.subList(0, limit) : rows;
        String nextCursor = hasMore
                ? Cursor.encode(pageRows.get(pageRows.size() - 1).getCreatedAt(), pageRows.get(pageRows.size() - 1).getId())
                : null;

        return new AuditPage(pageRows.stream().map(this::toResponse).toList(), nextCursor);
    }

    /** Códigos de ação para o filtro da tela — derivado do enum, nunca uma cópia manual. */
    public List<Map<String, String>> actionCatalog() {
        return Arrays.stream(AuditAction.values())
                .map(a -> Map.of("code", a.code(), "resourceType", a.defaultResourceType()))
                .toList();
    }

    private AuditLogResponse toResponse(AuditLog row) {
        String actorName = row.getActorUserId() == null ? null
                : userJpaRepository.findById(row.getActorUserId()).map(User::getName).orElse(null);
        return new AuditLogResponse(
                row.getId(), row.getTenantId(), row.getActorUserId(), actorName, row.getActorRole(),
                row.isActingAsPlatformAdmin(), row.getAction(), row.getResourceType(), row.getResourceId(),
                row.getSummary(), parse(row.getBefore()), parse(row.getAfter()), parse(row.getMetadata()),
                row.getRequestId(), row.getIp(), row.getUserAgent(), row.getCreatedAt());
    }

    private JsonNode parse(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(json);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static int clampLimit(Integer requested) {
        if (requested == null) {
            return DEFAULT_LIMIT;
        }
        return Math.max(1, Math.min(requested, MAX_LIMIT));
    }

    private record Cursor(Instant ts, UUID id) {
        static String encode(Instant ts, UUID id) {
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString((ts.toEpochMilli() + ":" + id).getBytes());
        }

        static Cursor decode(String raw) {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            try {
                String decoded = new String(Base64.getUrlDecoder().decode(raw));
                int sep = decoded.indexOf(':');
                return new Cursor(Instant.ofEpochMilli(Long.parseLong(decoded.substring(0, sep))),
                        UUID.fromString(decoded.substring(sep + 1)));
            } catch (RuntimeException ex) {
                return null; // cursor inválido -> primeira página
            }
        }
    }
}

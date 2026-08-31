package com.crmimobiliario.domain.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Uma linha da trilha de auditoria (ver V19). Append-only: sem setter de
 * updated_at, e o banco recusa UPDATE/DELETE para o role da aplicação. Escrita
 * só pelo {@code AuditService}.
 */
@Entity
@Table(name = "audit_log")
@Getter
@Setter
@NoArgsConstructor
public class AuditLog {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "actor_user_id", columnDefinition = "uuid", updatable = false)
    private UUID actorUserId;

    @Column(name = "actor_role", nullable = false, length = 30, updatable = false)
    private String actorRole;

    @Column(name = "acting_as_platform_admin", nullable = false, updatable = false)
    private boolean actingAsPlatformAdmin;

    @Column(nullable = false, length = 60, updatable = false)
    private String action;

    @Column(name = "resource_type", nullable = false, length = 40, updatable = false)
    private String resourceType;

    @Column(name = "resource_id", columnDefinition = "uuid", updatable = false)
    private UUID resourceId;

    @Column(nullable = false, length = 500, updatable = false)
    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", updatable = false)
    private String before;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", updatable = false)
    private String after;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", updatable = false)
    private String metadata;

    @Column(name = "request_id", length = 64, updatable = false)
    private String requestId;

    @Column(length = 64, updatable = false)
    private String ip;

    @Column(name = "user_agent", length = 400, updatable = false)
    private String userAgent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}

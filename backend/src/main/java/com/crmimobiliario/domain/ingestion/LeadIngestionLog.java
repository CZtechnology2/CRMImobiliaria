package com.crmimobiliario.domain.ingestion;

import com.crmimobiliario.domain.lead.LeadSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/**
 * Registro de auditoria de uma tentativa de ingestão de lead (webhook ou
 * importação). Criado com status QUEUED de forma síncrona (antes de publicar
 * na fila) para que o chamador externo sempre tenha um id para consultar o
 * resultado, mesmo que o processamento assíncrono ainda não tenha rodado.
 */
@Entity
@Table(name = "lead_ingestion_logs")
@Getter
@Setter
@NoArgsConstructor
public class LeadIngestionLog {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeadSource source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private IngestionChannel integration;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IngestionStatus status = IngestionStatus.QUEUED;

    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "lead_id", columnDefinition = "uuid")
    private UUID leadId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "processed_at")
    private Instant processedAt;
}

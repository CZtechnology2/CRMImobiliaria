package com.crmimobiliario.domain.ingestion;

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
 * Trava de idempotência de um evento de ingestão (webhook ou linha de
 * importação). A unicidade de {@code (tenantId, channel, externalId)} — não
 * qualquer campo aqui — é o que garante que o mesmo evento nunca vira dois
 * leads: ver {@link com.crmimobiliario.application.ingestion.IngestionIdempotencyService}
 * para como o 23505 dessa constraint é usado como sinal de "já vi este
 * evento".
 */
@Entity
@Table(name = "ingestion_idempotency")
@Getter
@Setter
@NoArgsConstructor
public class IngestionIdempotencyRecord {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false, updatable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private IngestionChannel channel;

    @Column(name = "external_id", length = 255, nullable = false, updatable = false)
    private String externalId;

    @Column(name = "ingestion_log_id", columnDefinition = "uuid")
    private UUID ingestionLogId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}

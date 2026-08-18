package com.crmimobiliario.domain.lead;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/**
 * Um imóvel sugerido pela IA para um lead (Fase 9). A lista de candidatos já
 * chega filtrada deterministicamente (cidade/tipo/preço, ver
 * LeadAiInsightProcessor) — a IA só ranqueia e justifica, nunca inventa um
 * imóvel fora da lista, então {@code propertyId} sempre referencia um imóvel
 * real do tenant.
 */
@Entity
@Table(name = "lead_ai_property_suggestions")
@Getter
@Setter
@NoArgsConstructor
public class LeadAiPropertySuggestion {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(name = "lead_id", columnDefinition = "uuid", nullable = false)
    private UUID leadId;

    @Column(name = "property_id", columnDefinition = "uuid", nullable = false)
    private UUID propertyId;

    @Column(nullable = false)
    private int position;

    @Column(columnDefinition = "text")
    private String reasoning;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}

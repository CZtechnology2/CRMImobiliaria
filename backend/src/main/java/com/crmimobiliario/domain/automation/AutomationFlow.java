package com.crmimobiliario.domain.automation;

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
 * Fluxo de automação visual (Fase 10): grafo de nodes/edges serializado em
 * {@code definition} (contrato em AutomationFlowDefinition), interpretado
 * pelo AutomationEngineProcessor sempre que o {@code triggerType} configurado
 * dispara para o tenant. Só fluxos {@code active} são avaliados.
 */
@Entity
@Table(name = "automation_flows")
@Getter
@Setter
@NoArgsConstructor
public class AutomationFlow {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private String name;

    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 30)
    private AutomationTriggerType triggerType;

    @Column(nullable = false)
    private boolean active = false;

    @Column(nullable = false, columnDefinition = "text")
    private String definition;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}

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
 * Uma execução (uma "corrida") de um AutomationFlow, disparada por um evento.
 * {@code context} é o mapa de dados acumulado durante a execução, serializado
 * em JSON — persistido sempre que a execução fica {@code WAITING} (node de
 * ação WAIT), para o AutomationResumeJob retomar de onde parou a partir de
 * {@code currentNodeId}.
 */
@Entity
@Table(name = "automation_executions")
@Getter
@Setter
@NoArgsConstructor
public class AutomationExecution {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(name = "flow_id", columnDefinition = "uuid", nullable = false)
    private UUID flowId;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 30)
    private AutomationTriggerType triggerType;

    @Column(name = "entity_id", columnDefinition = "uuid", nullable = false)
    private UUID entityId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AutomationExecutionStatus status;

    @Column(name = "current_node_id")
    private String currentNodeId;

    @Column(columnDefinition = "text")
    private String context;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt = Instant.now();

    @Column(name = "resume_at")
    private Instant resumeAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(columnDefinition = "text")
    private String error;
}

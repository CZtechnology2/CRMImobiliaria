package com.crmimobiliario.domain.pipeline;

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
 * Etapa configurável do funil (coluna do Kanban) de um tenant. O status
 * agregado do lead ({@code LeadStatus}) continua existindo à parte; quando
 * uma etapa é marcada como isWon/isLost, mover um lead para ela sincroniza
 * o status correspondente (ver LeadService#moveToStage).
 */
@Entity
@Table(name = "pipeline_stages")
@Getter
@Setter
@NoArgsConstructor
public class PipelineStage {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private String color = "#6b7280";

    @Column(name = "is_default", nullable = false)
    private boolean isDefault;

    @Column(name = "is_won", nullable = false)
    private boolean isWon;

    @Column(name = "is_lost", nullable = false)
    private boolean isLost;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}

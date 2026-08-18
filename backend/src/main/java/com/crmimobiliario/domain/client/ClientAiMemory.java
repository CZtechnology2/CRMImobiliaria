package com.crmimobiliario.domain.client;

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
 * Memória durável do agente de IA por CLIENTE (não por lead) — sobrevive a
 * leads fechados e recriados, para que um cliente que já conversou antes
 * seja reconhecido num atendimento futuro. {@code structuredPreferences} é
 * um JSON serializado como texto (sem tipo jsonb: nada consulta dentro dele
 * via SQL nesta fase).
 */
@Entity
@Table(name = "client_ai_memory")
@Getter
@Setter
@NoArgsConstructor
public class ClientAiMemory {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(name = "client_id", columnDefinition = "uuid", nullable = false, unique = true)
    private UUID clientId;

    @Column(columnDefinition = "text")
    private String summary;

    @Column(name = "structured_preferences", columnDefinition = "text")
    private String structuredPreferences;

    @Column(name = "last_interaction_at")
    private Instant lastInteractionAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}

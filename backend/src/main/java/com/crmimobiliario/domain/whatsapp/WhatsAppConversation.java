package com.crmimobiliario.domain.whatsapp;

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

@Entity
@Table(name = "whatsapp_conversations")
@Getter
@Setter
@NoArgsConstructor
public class WhatsAppConversation {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(name = "instance_id", columnDefinition = "uuid", nullable = false)
    private UUID instanceId;

    @Column(name = "contact_phone", nullable = false)
    private String contactPhone;

    @Column(name = "contact_name")
    private String contactName;

    @Column(name = "lead_id", columnDefinition = "uuid")
    private UUID leadId;

    @Column(name = "client_id", columnDefinition = "uuid")
    private UUID clientId;

    @Column(name = "responsible_user_id", columnDefinition = "uuid")
    private UUID responsibleUserId;

    /** Não-nulo = um humano está atendendo (assumiu manualmente ou a IA transferiu); nulo + instância com IA ligada = a IA responde. */
    @Column(name = "handed_off_at")
    private Instant handedOffAt;

    @Column(name = "ai_failure_count", nullable = false)
    private int aiFailureCount = 0;

    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}

package com.crmimobiliario.domain.conversation;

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

/** Uma conversa com um contato externo, em qualquer canal — uma linha por contato por instância. */
@Entity
@Table(name = "conversations")
@Getter
@Setter
@NoArgsConstructor
public class Conversation {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(name = "instance_id", columnDefinition = "uuid", nullable = false)
    private UUID instanceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Channel channel = Channel.WHATSAPP;

    /** Telefone (WhatsApp) ou PSID/IGSID (Messenger/Instagram) — identificador do contato naquele canal. */
    @Column(name = "contact_identifier", nullable = false, length = 200)
    private String contactIdentifier;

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

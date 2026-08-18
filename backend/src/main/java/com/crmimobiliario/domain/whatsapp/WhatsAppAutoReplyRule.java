package com.crmimobiliario.domain.whatsapp;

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
 * Regra simples de resposta automática: ou dispara para toda mensagem
 * recebida (ex.: aviso de fora do horário) ou apenas quando o texto contém
 * uma palavra-chave (case-insensitive). Sem IA ainda — isso é Fase 9.
 */
@Entity
@Table(name = "whatsapp_auto_reply_rules")
@Getter
@Setter
@NoArgsConstructor
public class WhatsAppAutoReplyRule {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(name = "instance_id", columnDefinition = "uuid")
    private UUID instanceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 20)
    private AutoReplyTriggerType triggerType;

    private String keyword;

    @Column(name = "response_message", nullable = false, columnDefinition = "text")
    private String responseMessage;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}

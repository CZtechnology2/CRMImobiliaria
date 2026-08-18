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
 * Um número de WhatsApp conectado via WPPConnect. {@code providerInstanceName}
 * é o nome de sessão enviado ao WPPConnect (único no servidor, por isso
 * prefixado com o tenant) — diferente de {@code name}, o rótulo que o tenant
 * escolhe para exibição. {@code providerToken} é o Bearer token específico da
 * sessão (trocado uma vez pela {@code secretKey} via generate-token) que
 * autentica as chamadas seguintes daquela instância. {@code webhookToken}
 * identifica o tenant/instância nas requisições públicas que o WPPConnect
 * envia de volta (mesmo padrão de segurança do webhook_token da Fase 5:
 * segredo longo na URL, sem JWT).
 */
@Entity
@Table(name = "whatsapp_instances")
@Getter
@Setter
@NoArgsConstructor
public class WhatsAppInstance {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private String name;

    @Column(name = "provider_instance_name", nullable = false, unique = true)
    private String providerInstanceName;

    @Column(name = "provider_token")
    private String providerToken;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WhatsAppInstanceStatus status = WhatsAppInstanceStatus.CONNECTING;

    @Column(name = "qr_code_base64", columnDefinition = "text")
    private String qrCodeBase64;

    @Column(name = "pairing_phone_number")
    private String pairingPhoneNumber;

    @Column(name = "phone_pairing_code")
    private String phonePairingCode;

    @Column(name = "webhook_token", nullable = false, unique = true, length = 64)
    private String webhookToken;

    @Column(name = "ai_agent_enabled", nullable = false)
    private boolean aiAgentEnabled = false;

    @Column(name = "last_connected_at")
    private Instant lastConnectedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}

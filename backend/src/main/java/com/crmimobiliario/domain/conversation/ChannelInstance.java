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

/**
 * Uma conexão de canal de mensageria (WhatsApp via WPPConnect, ou Instagram/
 * Messenger via Meta Graph API) pertencente a um tenant. {@code providerInstanceName}
 * é o nome de sessão enviado ao WPPConnect (único no servidor, por isso
 * prefixado com o tenant) — só faz sentido para {@code Channel.WHATSAPP}, fica
 * nulo nos canais Meta. {@code providerToken} é o Bearer token da sessão do
 * WPPConnect OU o Page Access Token da Meta, dependendo do canal — um único
 * campo de credencial, o significado varia por {@code channel}.
 * {@code externalAccountId} é o identificador genérico da conta do lado de
 * fora (telefone para WhatsApp, Page ID/IG Business Account ID para Meta).
 * {@code webhookToken} identifica o tenant/instância nas requisições públicas
 * que o WPPConnect envia de volta (mesmo padrão de segurança do webhook_token
 * da Fase 5: segredo longo na URL, sem JWT) — não é usado pelos canais Meta,
 * que resolvem o tenant pelo conteúdo do payload (ver MetaWebhookService).
 */
@Entity
@Table(name = "channel_instances")
@Getter
@Setter
@NoArgsConstructor
public class ChannelInstance {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Channel channel = Channel.WHATSAPP;

    @Column(nullable = false)
    private String name;

    @Column(name = "provider_instance_name", nullable = false, unique = true)
    private String providerInstanceName;

    @Column(name = "provider_token")
    private String providerToken;

    @Column(name = "external_account_id")
    private String externalAccountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChannelInstanceStatus status = ChannelInstanceStatus.CONNECTING;

    @Column(name = "qr_code_base64", columnDefinition = "text")
    private String qrCodeBase64;

    @Column(name = "pairing_phone_number")
    private String pairingPhoneNumber;

    @Column(name = "phone_pairing_code")
    private String phonePairingCode;

    @Column(name = "webhook_token", nullable = false, unique = true, length = 64)
    private String webhookToken;

    @Column(name = "meta_page_id", length = 50)
    private String metaPageId;

    @Column(name = "meta_ig_business_account_id", length = 50)
    private String metaIgBusinessAccountId;

    @Column(name = "ai_agent_enabled", nullable = false)
    private boolean aiAgentEnabled = false;

    @Column(name = "last_connected_at")
    private Instant lastConnectedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}

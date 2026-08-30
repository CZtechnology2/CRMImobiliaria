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
 * Um contato que pediu para não receber mais mensagens (respondeu "SAIR" ou
 * equivalente, ou foi marcado manualmente). Ver {@code WhatsAppOptOutGuard}
 * — nenhum envio automatizado (campanha, automação, agente de IA) verifica
 * esta tabela antes de despachar, e nenhum chega a um número aqui listado.
 */
@Entity
@Table(name = "whatsapp_opt_outs")
@Getter
@Setter
@NoArgsConstructor
public class WhatsAppOptOut {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(nullable = false, length = 30)
    private String phone;

    @Column(columnDefinition = "text")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OptOutSource source;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}

package com.crmimobiliario.realtime;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Ponto único de saída para eventos em tempo real. Dois canais:
 * {@code notifyUser} entrega para um usuário específico (fila privada,
 * roteada pelo Principal setado no handshake — ver
 * {@link StompAuthChannelInterceptor}); {@code broadcastTenant} entrega para
 * todo mundo do tenant conectado a um tópico (ex.: quadro do pipeline,
 * presença). Nunca lança em caso de falha de entrega — um usuário
 * desconectado não deve derrubar a transação que gerou o evento.
 */
@Component
@RequiredArgsConstructor
public class RealtimeEventPublisher {

    private final SimpMessagingTemplate messagingTemplate;

    public void notifyUser(UUID userId, String destination, Object payload) {
        messagingTemplate.convertAndSendToUser(userId.toString(), destination, payload);
    }

    public void broadcastTenant(UUID tenantId, String topic, Object payload) {
        messagingTemplate.convertAndSend("/topic/tenant." + tenantId + "." + topic, payload);
    }
}

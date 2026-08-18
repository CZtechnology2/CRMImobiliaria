package com.crmimobiliario.realtime;

import com.crmimobiliario.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;

/**
 * Liga o ciclo de vida da sessão STOMP (aberta/fechada) ao {@link PresenceRegistry}
 * e transmite a mudança para o tópico de presença do tenant. O Principal
 * setado por {@link StompAuthChannelInterceptor} no CONNECT é propagado pelo
 * Spring automaticamente para os eventos de conexão/desconexão da mesma
 * sessão — não é preciso guardar tenantId/userId manualmente em outro lugar.
 */
@Component
@RequiredArgsConstructor
public class PresenceEventListener {

    private final PresenceRegistry presenceRegistry;
    private final RealtimeEventPublisher realtimeEventPublisher;

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        AuthenticatedUser user = resolve(event.getUser());
        if (user == null || user.tenantId() == null) {
            return;
        }
        if (presenceRegistry.registerConnect(user.tenantId(), user.userId())) {
            realtimeEventPublisher.broadcastTenant(user.tenantId(), "presence", new PresenceEvent(user.userId(), true));
        }
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent event) {
        AuthenticatedUser user = resolve(event.getUser());
        if (user == null || user.tenantId() == null) {
            return;
        }
        if (presenceRegistry.registerDisconnect(user.tenantId(), user.userId())) {
            realtimeEventPublisher.broadcastTenant(user.tenantId(), "presence", new PresenceEvent(user.userId(), false));
        }
    }

    private AuthenticatedUser resolve(Principal principal) {
        if (principal instanceof Authentication authentication && authentication.getPrincipal() instanceof AuthenticatedUser au) {
            return au;
        }
        return null;
    }
}

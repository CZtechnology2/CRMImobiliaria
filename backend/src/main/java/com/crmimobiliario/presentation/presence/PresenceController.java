package com.crmimobiliario.presentation.presence;

import com.crmimobiliario.application.presence.PresenceResponse;
import com.crmimobiliario.realtime.PresenceRegistry;
import com.crmimobiliario.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Snapshot de "quem está online agora" para a carga inicial da página — o
 * tópico STOMP {@code /topic/tenant.{id}.presence} só entrega mudanças a
 * partir do momento em que o cliente se inscreve, então essa foto inicial é
 * necessária para não mostrar todo mundo como offline até a próxima conexão.
 */
@RestController
@RequestMapping("/api/v1/presence")
@RequiredArgsConstructor
@Tag(name = "Presença")
public class PresenceController {

    private final PresenceRegistry presenceRegistry;

    @GetMapping("/online")
    @PreAuthorize("hasAuthority('LEAD_VIEW')")
    public PresenceResponse online(@AuthenticationPrincipal AuthenticatedUser actor) {
        return new PresenceResponse(presenceRegistry.onlineUserIds(actor.tenantId()));
    }
}

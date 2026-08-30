package com.crmimobiliario.application.meta;

import com.crmimobiliario.domain.conversation.Channel;
import com.crmimobiliario.domain.conversation.ChannelInstanceStatus;

import java.time.Instant;
import java.util.UUID;

public record MetaInstanceResponse(
        UUID id,
        Channel channel,
        String name,
        String externalAccountId,
        ChannelInstanceStatus status,
        boolean aiAgentEnabled,
        Instant lastConnectedAt,
        Instant createdAt) {
}

package com.crmimobiliario.application.meta;

import com.crmimobiliario.domain.conversation.Channel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ConnectMetaInstanceRequest(
        @NotBlank String name,
        @NotNull Channel channel,
        String pageId,
        String igBusinessAccountId,
        @NotBlank String pageAccessToken) {
}

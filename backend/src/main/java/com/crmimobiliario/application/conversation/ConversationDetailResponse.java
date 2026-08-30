package com.crmimobiliario.application.conversation;

import java.util.List;

public record ConversationDetailResponse(ConversationResponse conversation, List<MessageResponse> messages) {
}

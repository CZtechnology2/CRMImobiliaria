package com.crmimobiliario.application.whatsapp;

import java.util.List;

public record WhatsAppConversationDetailResponse(WhatsAppConversationResponse conversation, List<WhatsAppMessageResponse> messages) {
}

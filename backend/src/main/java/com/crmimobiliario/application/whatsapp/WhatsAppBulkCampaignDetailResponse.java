package com.crmimobiliario.application.whatsapp;

import java.util.List;

public record WhatsAppBulkCampaignDetailResponse(WhatsAppBulkCampaignResponse campaign, List<WhatsAppBulkRecipientResponse> recipients) {
}

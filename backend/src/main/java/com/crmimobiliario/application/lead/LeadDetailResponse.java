package com.crmimobiliario.application.lead;

import com.crmimobiliario.application.attachment.AttachmentResponse;

import java.util.List;

public record LeadDetailResponse(
        LeadResponse lead,
        List<LeadNoteResponse> notes,
        List<LeadActivityResponse> activities,
        List<AttachmentResponse> attachments,
        List<EntityRef> aiSuggestedProperties
) {
}

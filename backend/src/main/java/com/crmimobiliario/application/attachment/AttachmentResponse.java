package com.crmimobiliario.application.attachment;

import com.crmimobiliario.domain.attachment.MediaType;

import java.time.Instant;
import java.util.UUID;

public record AttachmentResponse(
        UUID id,
        String fileName,
        String contentType,
        long sizeBytes,
        MediaType mediaType,
        Integer position,
        String downloadUrl,
        Instant createdAt
) {
}

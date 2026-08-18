package com.crmimobiliario.presentation.attachment;

import com.crmimobiliario.application.attachment.AttachmentService;
import com.crmimobiliario.domain.attachment.Attachment;
import com.crmimobiliario.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/attachments")
@RequiredArgsConstructor
@Tag(name = "Anexos", description = "Download e remoção de documentos, fotos e vídeos enviados")
public class AttachmentController {

    private final AttachmentService attachmentService;

    @GetMapping("/{id}/download")
    @PreAuthorize("hasAnyAuthority('LEAD_VIEW', 'PROPERTY_VIEW')")
    public ResponseEntity<Resource> download(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        AttachmentService.DownloadableFile file = attachmentService.download(id, actor);
        Attachment attachment = file.attachment();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + attachment.getFileName() + "\"")
                .contentType(org.springframework.http.MediaType.parseMediaType(attachment.getContentType()))
                .body(file.resource());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('LEAD_UPDATE', 'PROPERTY_UPDATE')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        attachmentService.delete(id, actor);
        return ResponseEntity.noContent().build();
    }
}

package com.crmimobiliario.presentation.lead;

import com.crmimobiliario.application.ai.GenerateMessageRequest;
import com.crmimobiliario.application.ai.GenerateMessageResponse;
import com.crmimobiliario.application.ai.LeadAiAssistantService;
import com.crmimobiliario.application.attachment.AttachmentResponse;
import com.crmimobiliario.application.lead.AddNoteRequest;
import com.crmimobiliario.application.lead.LeadDetailResponse;
import com.crmimobiliario.application.lead.LeadNoteResponse;
import com.crmimobiliario.application.lead.LeadRequest;
import com.crmimobiliario.application.lead.LeadResponse;
import com.crmimobiliario.application.lead.LeadService;
import com.crmimobiliario.application.pipeline.AssignLeadRequest;
import com.crmimobiliario.application.pipeline.MoveLeadStageRequest;
import com.crmimobiliario.domain.lead.LeadSource;
import com.crmimobiliario.domain.lead.LeadStatus;
import com.crmimobiliario.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/leads")
@RequiredArgsConstructor
@Tag(name = "Leads")
public class LeadController {

    private final LeadService leadService;
    private final LeadAiAssistantService leadAiAssistantService;

    @GetMapping
    @PreAuthorize("hasAuthority('LEAD_VIEW')")
    public List<LeadResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) LeadStatus status,
            @RequestParam(required = false) LeadSource source,
            @RequestParam(required = false) UUID responsibleUserId,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String search) {
        return leadService.listLeads(actor, status, source, responsibleUserId, city, search);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('LEAD_VIEW')")
    public LeadDetailResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return leadService.getLeadDetail(id, actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('LEAD_CREATE')")
    public ResponseEntity<LeadResponse> create(
            @Valid @RequestBody LeadRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(leadService.createLead(request, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('LEAD_UPDATE')")
    public LeadResponse update(
            @PathVariable UUID id, @Valid @RequestBody LeadRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return leadService.updateLead(id, request, actor);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('LEAD_DELETE')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        leadService.deleteLead(id, actor);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/notes")
    @PreAuthorize("hasAuthority('LEAD_UPDATE')")
    public ResponseEntity<LeadNoteResponse> addNote(
            @PathVariable UUID id, @Valid @RequestBody AddNoteRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(leadService.addNote(id, request, actor));
    }

    @PostMapping("/{id}/tags/{tagId}")
    @PreAuthorize("hasAuthority('LEAD_UPDATE')")
    public LeadResponse addTag(@PathVariable UUID id, @PathVariable UUID tagId, @AuthenticationPrincipal AuthenticatedUser actor) {
        return leadService.addTag(id, tagId, actor);
    }

    @DeleteMapping("/{id}/tags/{tagId}")
    @PreAuthorize("hasAuthority('LEAD_UPDATE')")
    public LeadResponse removeTag(@PathVariable UUID id, @PathVariable UUID tagId, @AuthenticationPrincipal AuthenticatedUser actor) {
        return leadService.removeTag(id, tagId, actor);
    }

    @PostMapping("/{id}/attachments")
    @PreAuthorize("hasAuthority('LEAD_UPDATE')")
    public ResponseEntity<AttachmentResponse> uploadAttachment(
            @PathVariable UUID id, @RequestParam MultipartFile file, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(leadService.uploadAttachment(id, file, actor));
    }

    @PostMapping("/{sourceId}/merge/{targetId}")
    @PreAuthorize("hasAuthority('LEAD_MERGE')")
    public LeadResponse merge(
            @PathVariable UUID sourceId, @PathVariable UUID targetId, @AuthenticationPrincipal AuthenticatedUser actor) {
        return leadService.mergeLeads(sourceId, targetId, actor);
    }

    @PatchMapping("/{id}/stage")
    @PreAuthorize("hasAuthority('LEAD_UPDATE')")
    public LeadResponse moveToStage(
            @PathVariable UUID id, @Valid @RequestBody MoveLeadStageRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return leadService.moveToStage(id, request, actor);
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAuthority('LEAD_UPDATE')")
    public LeadResponse assign(
            @PathVariable UUID id, @Valid @RequestBody AssignLeadRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return leadService.assignAgent(id, request, actor);
    }

    @PostMapping("/{id}/distribute")
    @PreAuthorize("hasAuthority('LEAD_DISTRIBUTE')")
    public LeadResponse distribute(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return leadService.redistribute(id, actor);
    }

    @PostMapping("/{id}/ai/messages/generate")
    @PreAuthorize("hasAuthority('LEAD_VIEW')")
    public GenerateMessageResponse generateMessage(
            @PathVariable UUID id, @RequestBody(required = false) GenerateMessageRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return leadAiAssistantService.generateMessage(id, request != null ? request : new GenerateMessageRequest(null), actor);
    }
}

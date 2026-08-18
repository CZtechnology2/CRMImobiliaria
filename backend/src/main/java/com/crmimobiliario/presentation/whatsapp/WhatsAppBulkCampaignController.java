package com.crmimobiliario.presentation.whatsapp;

import com.crmimobiliario.application.whatsapp.CreateBulkCampaignRequest;
import com.crmimobiliario.application.whatsapp.WhatsAppBulkCampaignDetailResponse;
import com.crmimobiliario.application.whatsapp.WhatsAppBulkCampaignResponse;
import com.crmimobiliario.application.whatsapp.WhatsAppBulkCampaignService;
import com.crmimobiliario.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/whatsapp/bulk-campaigns")
@RequiredArgsConstructor
@Tag(name = "WhatsApp")
public class WhatsAppBulkCampaignController {

    private final WhatsAppBulkCampaignService bulkCampaignService;

    @GetMapping
    @PreAuthorize("hasAuthority('WHATSAPP_BULK_SEND')")
    public List<WhatsAppBulkCampaignResponse> list(@AuthenticationPrincipal AuthenticatedUser actor) {
        return bulkCampaignService.listCampaigns(actor);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('WHATSAPP_BULK_SEND')")
    public WhatsAppBulkCampaignDetailResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return bulkCampaignService.getCampaign(id, actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('WHATSAPP_BULK_SEND')")
    public ResponseEntity<WhatsAppBulkCampaignResponse> create(
            @Valid @RequestBody CreateBulkCampaignRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(bulkCampaignService.createCampaign(request, actor));
    }
}

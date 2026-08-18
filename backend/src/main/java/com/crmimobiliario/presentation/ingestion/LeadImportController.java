package com.crmimobiliario.presentation.ingestion;

import com.crmimobiliario.application.ingestion.ImportMappingRequest;
import com.crmimobiliario.application.ingestion.ImportPreviewResponse;
import com.crmimobiliario.application.ingestion.ImportResultResponse;
import com.crmimobiliario.application.ingestion.LeadImportService;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api/v1/leads/import")
@RequiredArgsConstructor
@Tag(name = "Importação de leads")
public class LeadImportController {

    private final LeadImportService leadImportService;
    private final ObjectMapper objectMapper;

    @PostMapping("/preview")
    @PreAuthorize("hasAuthority('LEAD_CREATE')")
    public ImportPreviewResponse preview(@RequestParam MultipartFile file) {
        return leadImportService.preview(file);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('LEAD_CREATE')")
    public ImportResultResponse importLeads(
            @RequestParam MultipartFile file,
            @RequestParam String mapping,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        ImportMappingRequest mappingRequest = parseMapping(mapping);
        return leadImportService.importFile(file, mappingRequest, actor);
    }

    private ImportMappingRequest parseMapping(String mapping) {
        try {
            return objectMapper.readValue(mapping, ImportMappingRequest.class);
        } catch (RuntimeException ex) {
            throw new BusinessException("Mapeamento de colunas inválido");
        }
    }
}

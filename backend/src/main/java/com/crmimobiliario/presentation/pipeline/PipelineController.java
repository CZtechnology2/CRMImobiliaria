package com.crmimobiliario.presentation.pipeline;

import com.crmimobiliario.application.lead.LeadService;
import com.crmimobiliario.application.pipeline.PipelineBoardResponse;
import com.crmimobiliario.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pipeline")
@RequiredArgsConstructor
@Tag(name = "Pipeline")
public class PipelineController {

    private final LeadService leadService;

    @GetMapping("/board")
    @PreAuthorize("hasAuthority('LEAD_VIEW')")
    public PipelineBoardResponse board(@AuthenticationPrincipal AuthenticatedUser actor) {
        return leadService.getBoard(actor);
    }
}

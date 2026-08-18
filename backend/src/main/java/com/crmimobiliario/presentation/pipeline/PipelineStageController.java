package com.crmimobiliario.presentation.pipeline;

import com.crmimobiliario.application.pipeline.PipelineStageRequest;
import com.crmimobiliario.application.pipeline.PipelineStageResponse;
import com.crmimobiliario.application.pipeline.PipelineStageService;
import com.crmimobiliario.application.pipeline.ReorderRequest;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/pipeline/stages")
@RequiredArgsConstructor
@Tag(name = "Pipeline")
public class PipelineStageController {

    private final PipelineStageService pipelineStageService;

    @GetMapping
    @PreAuthorize("hasAuthority('LEAD_VIEW')")
    public List<PipelineStageResponse> list(@AuthenticationPrincipal AuthenticatedUser actor) {
        return pipelineStageService.list(actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PIPELINE_MANAGE')")
    public ResponseEntity<PipelineStageResponse> create(
            @Valid @RequestBody PipelineStageRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pipelineStageService.create(request, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PIPELINE_MANAGE')")
    public PipelineStageResponse update(
            @PathVariable UUID id, @Valid @RequestBody PipelineStageRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return pipelineStageService.update(id, request, actor);
    }

    @PutMapping("/reorder")
    @PreAuthorize("hasAuthority('PIPELINE_MANAGE')")
    public ResponseEntity<Void> reorder(@Valid @RequestBody ReorderRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        pipelineStageService.reorder(request, actor);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('PIPELINE_MANAGE')")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id, @RequestParam UUID targetStageId, @AuthenticationPrincipal AuthenticatedUser actor) {
        pipelineStageService.delete(id, targetStageId, actor);
        return ResponseEntity.noContent().build();
    }
}

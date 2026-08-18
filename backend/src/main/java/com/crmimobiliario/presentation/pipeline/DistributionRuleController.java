package com.crmimobiliario.presentation.pipeline;

import com.crmimobiliario.application.pipeline.DistributionRuleRequest;
import com.crmimobiliario.application.pipeline.DistributionRuleResponse;
import com.crmimobiliario.application.pipeline.DistributionRuleService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/pipeline/distribution-rules")
@RequiredArgsConstructor
@Tag(name = "Pipeline")
public class DistributionRuleController {

    private final DistributionRuleService distributionRuleService;

    @GetMapping
    @PreAuthorize("hasAuthority('PIPELINE_MANAGE')")
    public List<DistributionRuleResponse> list(@AuthenticationPrincipal AuthenticatedUser actor) {
        return distributionRuleService.list(actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PIPELINE_MANAGE')")
    public ResponseEntity<DistributionRuleResponse> create(
            @Valid @RequestBody DistributionRuleRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(distributionRuleService.create(request, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PIPELINE_MANAGE')")
    public DistributionRuleResponse update(
            @PathVariable UUID id, @Valid @RequestBody DistributionRuleRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return distributionRuleService.update(id, request, actor);
    }

    @PutMapping("/reorder")
    @PreAuthorize("hasAuthority('PIPELINE_MANAGE')")
    public ResponseEntity<Void> reorder(@Valid @RequestBody ReorderRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        distributionRuleService.reorder(request, actor);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('PIPELINE_MANAGE')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        distributionRuleService.delete(id, actor);
        return ResponseEntity.noContent().build();
    }
}

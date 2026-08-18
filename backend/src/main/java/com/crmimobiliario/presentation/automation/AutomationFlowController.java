package com.crmimobiliario.presentation.automation;

import com.crmimobiliario.application.automation.AutomationExecutionResponse;
import com.crmimobiliario.application.automation.AutomationFlowRequest;
import com.crmimobiliario.application.automation.AutomationFlowResponse;
import com.crmimobiliario.application.automation.AutomationFlowService;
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
@RequestMapping("/api/v1/automations")
@RequiredArgsConstructor
@Tag(name = "Automation")
public class AutomationFlowController {

    private final AutomationFlowService automationFlowService;

    @GetMapping
    @PreAuthorize("hasAuthority('AUTOMATION_VIEW')")
    public List<AutomationFlowResponse> list(@AuthenticationPrincipal AuthenticatedUser actor) {
        return automationFlowService.list(actor);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('AUTOMATION_VIEW')")
    public AutomationFlowResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return automationFlowService.get(id, actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public ResponseEntity<AutomationFlowResponse> create(
            @Valid @RequestBody AutomationFlowRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(automationFlowService.create(request, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public AutomationFlowResponse update(
            @PathVariable UUID id, @Valid @RequestBody AutomationFlowRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return automationFlowService.update(id, request, actor);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        automationFlowService.delete(id, actor);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public AutomationFlowResponse activate(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return automationFlowService.activate(id, actor);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public AutomationFlowResponse deactivate(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return automationFlowService.deactivate(id, actor);
    }

    @GetMapping("/{id}/executions")
    @PreAuthorize("hasAuthority('AUTOMATION_VIEW')")
    public List<AutomationExecutionResponse> listExecutions(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return automationFlowService.listExecutions(id, actor);
    }

    @GetMapping("/executions/{executionId}")
    @PreAuthorize("hasAuthority('AUTOMATION_VIEW')")
    public AutomationExecutionResponse getExecution(@PathVariable UUID executionId, @AuthenticationPrincipal AuthenticatedUser actor) {
        return automationFlowService.getExecution(executionId, actor);
    }
}

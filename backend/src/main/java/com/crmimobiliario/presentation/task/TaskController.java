package com.crmimobiliario.presentation.task;

import com.crmimobiliario.application.task.TaskRequest;
import com.crmimobiliario.application.task.TaskResponse;
import com.crmimobiliario.application.task.TaskService;
import com.crmimobiliario.domain.task.TaskStatus;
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
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
@Tag(name = "Tarefas")
public class TaskController {

    private final TaskService taskService;

    @GetMapping
    @PreAuthorize("hasAuthority('TASK_VIEW')")
    public List<TaskResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) UUID assignedUserId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) UUID leadId) {
        return taskService.listTasks(actor, assignedUserId, status, leadId);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('TASK_VIEW')")
    public TaskResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return taskService.getTask(id, actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('TASK_CREATE')")
    public ResponseEntity<TaskResponse> create(
            @Valid @RequestBody TaskRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.createTask(request, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('TASK_UPDATE')")
    public TaskResponse update(
            @PathVariable UUID id, @Valid @RequestBody TaskRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return taskService.updateTask(id, request, actor);
    }

    @PostMapping("/{id}/checklist/{itemId}/toggle")
    @PreAuthorize("hasAuthority('TASK_UPDATE')")
    public TaskResponse toggleChecklistItem(
            @PathVariable UUID id, @PathVariable UUID itemId, @AuthenticationPrincipal AuthenticatedUser actor) {
        return taskService.toggleChecklistItem(id, itemId, actor);
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('TASK_UPDATE')")
    public TaskResponse complete(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return taskService.completeTask(id, actor);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('TASK_DELETE')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        taskService.deleteTask(id, actor);
        return ResponseEntity.noContent().build();
    }
}

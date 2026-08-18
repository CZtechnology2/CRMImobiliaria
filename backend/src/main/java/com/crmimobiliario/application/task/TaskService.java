package com.crmimobiliario.application.task;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadActivity;
import com.crmimobiliario.domain.lead.LeadActivityType;
import com.crmimobiliario.domain.task.Task;
import com.crmimobiliario.domain.task.TaskChecklistItem;
import com.crmimobiliario.domain.task.TaskStatus;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.infrastructure.persistence.LeadActivityJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.TaskChecklistItemJpaRepository;
import com.crmimobiliario.infrastructure.persistence.TaskJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskJpaRepository taskJpaRepository;
    private final TaskChecklistItemJpaRepository checklistItemJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final LeadActivityJpaRepository leadActivityJpaRepository;
    private final UserJpaRepository userJpaRepository;

    @Transactional(readOnly = true)
    public List<TaskResponse> listTasks(AuthenticatedUser actor, UUID assignedUserId, TaskStatus status, UUID leadId) {
        Specification<Task> spec = buildFilter(actor.tenantId(), assignedUserId, status, leadId);
        return toResponses(taskJpaRepository.findAll(spec));
    }

    @Transactional(readOnly = true)
    public TaskResponse getTask(UUID id, AuthenticatedUser actor) {
        return toResponse(findOwned(id, actor));
    }

    @Transactional
    public TaskResponse createTask(TaskRequest request, AuthenticatedUser actor) {
        UUID assignedUserId = request.assignedUserId() != null ? request.assignedUserId() : actor.userId();
        userJpaRepository.findByIdAndTenantId(assignedUserId, actor.tenantId())
                .orElseThrow(() -> new BusinessException("Usuário responsável não pertence ao seu tenant"));

        Task task = new Task();
        task.setTenantId(actor.tenantId());
        task.setCreatedByUserId(actor.userId());
        task.setAssignedUserId(assignedUserId);
        applyRequest(task, request, actor);
        task = taskJpaRepository.save(task);
        saveChecklist(task, request.checklistItems());

        if (task.getLeadId() != null) {
            logLeadActivity(task, LeadActivityType.TASK_CREATED, "Tarefa criada: " + task.getTitle(), actor);
        }

        return toResponse(task);
    }

    /**
     * Cria uma tarefa fora de uma requisição HTTP (sem {@link AuthenticatedUser}
     * disponível) — usado pelo MessageAiAnalysisProcessor (Fase 9) quando a IA
     * detecta uma mensagem urgente. Sem autor humano: {@code createdByUserId}
     * é preenchido com o próprio responsável, já que a coluna não aceita nulo
     * e a tarefa não é exposta na API com esse campo mesmo (ver TaskResponse).
     */
    @Transactional
    public void createSystemTask(UUID tenantId, UUID assignedUserId, UUID leadId, String title, String description) {
        Task task = new Task();
        task.setTenantId(tenantId);
        task.setAssignedUserId(assignedUserId);
        task.setCreatedByUserId(assignedUserId);
        task.setTitle(title);
        task.setDescription(description);
        task.setLeadId(leadId);
        taskJpaRepository.save(task);

        if (leadId != null) {
            LeadActivity activity = new LeadActivity();
            activity.setTenantId(tenantId);
            activity.setLeadId(leadId);
            activity.setType(LeadActivityType.TASK_CREATED);
            activity.setDescription("Tarefa criada automaticamente pela IA: " + title);
            leadActivityJpaRepository.save(activity);
        }
    }

    @Transactional
    public TaskResponse updateTask(UUID id, TaskRequest request, AuthenticatedUser actor) {
        Task task = findOwned(id, actor);
        if (request.assignedUserId() != null) {
            userJpaRepository.findByIdAndTenantId(request.assignedUserId(), actor.tenantId())
                    .orElseThrow(() -> new BusinessException("Usuário responsável não pertence ao seu tenant"));
            task.setAssignedUserId(request.assignedUserId());
        }
        applyRequest(task, request, actor);
        task.setUpdatedAt(Instant.now());
        task = taskJpaRepository.save(task);

        if (request.checklistItems() != null) {
            checklistItemJpaRepository.deleteAllByTaskId(task.getId());
            saveChecklist(task, request.checklistItems());
        }

        return toResponse(task);
    }

    @Transactional
    public TaskResponse toggleChecklistItem(UUID taskId, UUID itemId, AuthenticatedUser actor) {
        Task task = findOwned(taskId, actor);
        TaskChecklistItem item = checklistItemJpaRepository.findAllByTaskIdOrderByPositionAsc(task.getId()).stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Item de checklist não encontrado"));
        item.setDone(!item.isDone());
        checklistItemJpaRepository.save(item);
        return toResponse(task);
    }

    @Transactional
    public TaskResponse completeTask(UUID id, AuthenticatedUser actor) {
        Task task = findOwned(id, actor);
        if (task.getStatus() == TaskStatus.DONE) {
            throw new BusinessException("Tarefa já está concluída");
        }
        task.setStatus(TaskStatus.DONE);
        task.setCompletedAt(Instant.now());
        task.setUpdatedAt(Instant.now());
        task = taskJpaRepository.save(task);

        if (task.getLeadId() != null) {
            logLeadActivity(task, LeadActivityType.TASK_COMPLETED, "Tarefa concluída: " + task.getTitle(), actor);
        }

        return toResponse(task);
    }

    @Transactional
    public void deleteTask(UUID id, AuthenticatedUser actor) {
        Task task = findOwned(id, actor);
        checklistItemJpaRepository.deleteAllByTaskId(task.getId());
        taskJpaRepository.delete(task);
    }

    private Task findOwned(UUID id, AuthenticatedUser actor) {
        return taskJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tarefa não encontrada"));
    }

    private void applyRequest(Task task, TaskRequest request, AuthenticatedUser actor) {
        task.setTitle(request.title());
        task.setDescription(request.description());
        task.setDueAt(request.dueAt());

        if (request.leadId() != null) {
            leadJpaRepository.findByIdAndTenantId(request.leadId(), actor.tenantId())
                    .orElseThrow(() -> new BusinessException("Lead informado não pertence ao seu tenant"));
        }
        task.setLeadId(request.leadId());
    }

    private void saveChecklist(Task task, List<String> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        List<TaskChecklistItem> checklist = new ArrayList<>();
        int position = 0;
        for (String text : items) {
            TaskChecklistItem item = new TaskChecklistItem();
            item.setTenantId(task.getTenantId());
            item.setTaskId(task.getId());
            item.setText(text);
            item.setPosition(position++);
            checklist.add(item);
        }
        checklistItemJpaRepository.saveAll(checklist);
    }

    private void logLeadActivity(Task task, LeadActivityType type, String description, AuthenticatedUser actor) {
        Lead lead = leadJpaRepository.findById(task.getLeadId()).orElse(null);
        if (lead == null) {
            return;
        }
        LeadActivity activity = new LeadActivity();
        activity.setTenantId(lead.getTenantId());
        activity.setLeadId(lead.getId());
        activity.setType(type);
        activity.setDescription(description);
        activity.setActorUserId(actor.userId());
        leadActivityJpaRepository.save(activity);
    }

    private Specification<Task> buildFilter(UUID tenantId, UUID assignedUserId, TaskStatus status, UUID leadId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            if (assignedUserId != null) predicates.add(cb.equal(root.get("assignedUserId"), assignedUserId));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (leadId != null) predicates.add(cb.equal(root.get("leadId"), leadId));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private List<TaskResponse> toResponses(List<Task> tasks) {
        Set<UUID> userIds = tasks.stream().map(Task::getAssignedUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<UUID> leadIds = tasks.stream().map(Task::getLeadId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<UUID, String> userNames = userJpaRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName));
        Map<UUID, String> leadNames = leadJpaRepository.findAllById(leadIds).stream()
                .collect(Collectors.toMap(Lead::getId, Lead::getName));

        return tasks.stream().map(task -> toResponse(task, userNames, leadNames)).toList();
    }

    private TaskResponse toResponse(Task task) {
        Map<UUID, String> userNames = userJpaRepository.findById(task.getAssignedUserId())
                .map(u -> Map.of(u.getId(), u.getName())).orElse(Map.of());
        Map<UUID, String> leadNames = task.getLeadId() == null ? Map.of()
                : leadJpaRepository.findById(task.getLeadId()).map(l -> Map.of(l.getId(), l.getName())).orElse(Map.of());
        return toResponse(task, userNames, leadNames);
    }

    private TaskResponse toResponse(Task task, Map<UUID, String> userNames, Map<UUID, String> leadNames) {
        EntityRef assignedTo = new EntityRef(task.getAssignedUserId(), userNames.get(task.getAssignedUserId()));
        EntityRef lead = task.getLeadId() == null ? null : new EntityRef(task.getLeadId(), leadNames.get(task.getLeadId()));
        List<ChecklistItemResponse> checklist = checklistItemJpaRepository.findAllByTaskIdOrderByPositionAsc(task.getId()).stream()
                .map(item -> new ChecklistItemResponse(item.getId(), item.getText(), item.isDone(), item.getPosition()))
                .toList();

        return new TaskResponse(
                task.getId(), task.getTitle(), task.getDescription(), task.getDueAt(), task.getStatus(),
                assignedTo, lead, task.getCompletedAt(), checklist, task.getCreatedAt(), task.getUpdatedAt());
    }
}

package com.crmimobiliario.application.lead;

import com.crmimobiliario.application.ai.LeadAiInsightMessage;
import com.crmimobiliario.application.ai.LeadAiInsightPublisher;
import com.crmimobiliario.application.audit.AuditService;
import com.crmimobiliario.domain.audit.AuditAction;
import com.crmimobiliario.application.attachment.AttachmentResponse;
import com.crmimobiliario.application.automation.AutomationTriggerMessage;
import com.crmimobiliario.application.automation.AutomationTriggerPublisher;
import com.crmimobiliario.domain.automation.AutomationTriggerType;
import com.crmimobiliario.application.attachment.AttachmentService;
import com.crmimobiliario.application.client.ClientService;
import com.crmimobiliario.application.notification.NotificationService;
import com.crmimobiliario.application.pipeline.AssignLeadRequest;
import com.crmimobiliario.application.pipeline.LeadDistributionEngine;
import com.crmimobiliario.application.pipeline.MoveLeadStageRequest;
import com.crmimobiliario.application.pipeline.PipelineBoardResponse;
import com.crmimobiliario.application.property.PropertyService;
import com.crmimobiliario.domain.client.Client;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadActivity;
import com.crmimobiliario.domain.lead.LeadActivityType;
import com.crmimobiliario.domain.lead.LeadAiPropertySuggestion;
import com.crmimobiliario.domain.lead.LeadNote;
import com.crmimobiliario.domain.lead.LeadSource;
import com.crmimobiliario.domain.lead.LeadStatus;
import com.crmimobiliario.domain.lead.Tag;
import com.crmimobiliario.domain.notification.NotificationType;
import com.crmimobiliario.domain.pipeline.PipelineStage;
import com.crmimobiliario.domain.property.Property;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.infrastructure.persistence.ClientJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadActivityJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadAiPropertySuggestionJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadNoteJpaRepository;
import com.crmimobiliario.infrastructure.persistence.PipelineStageJpaRepository;
import com.crmimobiliario.infrastructure.persistence.PropertyJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.realtime.RealtimeEventPublisher;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LeadService {

    private final LeadJpaRepository leadJpaRepository;
    private final LeadNoteJpaRepository leadNoteJpaRepository;
    private final LeadActivityJpaRepository leadActivityJpaRepository;
    private final LeadAiPropertySuggestionJpaRepository leadAiPropertySuggestionJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final ClientJpaRepository clientJpaRepository;
    private final PropertyJpaRepository propertyJpaRepository;
    private final PipelineStageJpaRepository pipelineStageJpaRepository;
    private final ClientService clientService;
    private final PropertyService propertyService;
    private final TagService tagService;
    private final AttachmentService attachmentService;
    private final LeadDistributionEngine distributionEngine;
    private final NotificationService notificationService;
    private final RealtimeEventPublisher realtimeEventPublisher;
    private final LeadAiInsightPublisher leadAiInsightPublisher;
    private final AutomationTriggerPublisher automationTriggerPublisher;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<LeadResponse> listLeads(AuthenticatedUser actor, LeadStatus status, LeadSource source,
                                          UUID responsibleUserId, String city, String search) {
        Specification<Lead> spec = buildFilter(actor.tenantId(), status, source, responsibleUserId, city, search);
        List<Lead> leads = leadJpaRepository.findAll(spec);
        return toResponses(leads);
    }

    @Transactional(readOnly = true)
    public LeadDetailResponse getLeadDetail(UUID id, AuthenticatedUser actor) {
        Lead lead = findOwned(id, actor);
        List<LeadNoteResponse> notes = buildNoteResponses(lead);
        List<LeadActivityResponse> activities = buildActivityResponses(lead);
        List<AttachmentResponse> attachments = attachmentService.listForLead(lead);
        List<EntityRef> aiSuggestedProperties = buildAiSuggestedProperties(lead);
        return new LeadDetailResponse(toResponse(lead), notes, activities, attachments, aiSuggestedProperties);
    }

    private List<EntityRef> buildAiSuggestedProperties(Lead lead) {
        List<LeadAiPropertySuggestion> suggestions = leadAiPropertySuggestionJpaRepository.findAllByLeadIdOrderByPositionAsc(lead.getId());
        Map<UUID, String> propertyTitles = propertyJpaRepository.findAllById(
                suggestions.stream().map(LeadAiPropertySuggestion::getPropertyId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Property::getId, Property::getTitle));
        return suggestions.stream()
                .map(s -> new EntityRef(s.getPropertyId(), propertyTitles.get(s.getPropertyId())))
                .toList();
    }

    @Transactional
    public LeadResponse createLead(LeadRequest request, AuthenticatedUser actor) {
        Lead lead = new Lead();
        lead.setTenantId(actor.tenantId());
        applyRequest(lead, request, actor);

        if (lead.getPipelineStageId() == null) {
            Optional<PipelineStage> defaultStage = pipelineStageJpaRepository.findByTenantIdAndIsDefaultTrue(actor.tenantId());
            if (defaultStage.isPresent()) {
                lead.setPipelineStageId(defaultStage.get().getId());
            }
        }

        lead = leadJpaRepository.save(lead);
        logActivity(lead, LeadActivityType.CREATED, "Lead criado", actor);
        broadcastPipelineEvent(actor.tenantId(), "lead-created", lead.getId());
        leadAiInsightPublisher.publish(new LeadAiInsightMessage(actor.tenantId(), lead.getId()));
        automationTriggerPublisher.publish(new AutomationTriggerMessage(actor.tenantId(), AutomationTriggerType.LEAD_CREATED, lead.getId()));

        if (lead.getResponsibleUserId() == null) {
            Lead finalLead = lead;
            distributionEngine.selectAgent(lead, actor.tenantId()).ifPresent(decision -> {
                finalLead.setResponsibleUserId(decision.userId());
                finalLead.setDistributedAt(Instant.now());
                finalLead.setDistributionRuleId(decision.ruleId());
                leadJpaRepository.save(finalLead);
                logActivity(finalLead, LeadActivityType.AUTO_ASSIGNED, "Lead distribuído automaticamente", actor);
                notifyAssignment(finalLead, decision.userId(), "Novo lead atribuído a você automaticamente");
            });
        }

        LeadResponse auditAfter = toResponse(lead);
        // actor.userId() == null -> ator de sistema (ingestão via webhook/fila):
        // não há SecurityContext, então o papel vem do próprio actor.
        String summary = "Lead \"" + lead.getName() + "\" criado";
        if (actor.userId() == null) {
            auditService.recordSystem(actor.role(), AuditAction.LEAD_CREATED, lead.getId(), summary, null, auditAfter);
        } else {
            auditService.record(AuditAction.LEAD_CREATED, lead.getId(), summary, null, auditAfter);
        }
        return auditAfter;
    }

    private void notifyAssignment(Lead lead, UUID userId, String title) {
        notificationService.create(lead.getTenantId(), userId, NotificationType.NEW_LEAD_ASSIGNED,
                title, "\"" + lead.getName() + "\" está sob sua responsabilidade agora", lead.getId(), null);
    }

    private void broadcastPipelineEvent(UUID tenantId, String type, UUID leadId) {
        realtimeEventPublisher.broadcastTenant(tenantId, "pipeline", Map.of("type", type, "leadId", leadId.toString()));
    }

    @Transactional
    public LeadResponse updateLead(UUID id, LeadRequest request, AuthenticatedUser actor) {
        Lead lead = findOwned(id, actor);

        LeadStatus previousStatus = lead.getStatus();
        UUID previousResponsible = lead.getResponsibleUserId();
        UUID previousClient = lead.getClientId();
        UUID previousProperty = lead.getPropertyId();
        LeadResponse auditBefore = toResponse(lead);

        applyRequest(lead, request, actor);
        lead.setUpdatedAt(Instant.now());
        lead = leadJpaRepository.save(lead);

        if (!Objects.equals(previousStatus, lead.getStatus())) {
            logActivity(lead, LeadActivityType.STATUS_CHANGED,
                    "Status alterado de " + previousStatus + " para " + lead.getStatus(), actor);
        }
        if (!Objects.equals(previousResponsible, lead.getResponsibleUserId())) {
            logActivity(lead, LeadActivityType.ASSIGNED, "Responsável pelo lead alterado", actor);
        }
        if (!Objects.equals(previousClient, lead.getClientId()) && lead.getClientId() != null) {
            logActivity(lead, LeadActivityType.CLIENT_LINKED, "Cliente vinculado ao lead", actor);
        }
        if (!Objects.equals(previousProperty, lead.getPropertyId()) && lead.getPropertyId() != null) {
            logActivity(lead, LeadActivityType.PROPERTY_LINKED, "Imóvel vinculado ao lead", actor);
        }
        if (Objects.equals(previousStatus, lead.getStatus()) && Objects.equals(previousResponsible, lead.getResponsibleUserId())
                && Objects.equals(previousClient, lead.getClientId()) && Objects.equals(previousProperty, lead.getPropertyId())) {
            logActivity(lead, LeadActivityType.UPDATED, "Dados do lead atualizados", actor);
        }
        automationTriggerPublisher.publish(new AutomationTriggerMessage(actor.tenantId(), AutomationTriggerType.LEAD_UPDATED, lead.getId()));

        LeadResponse auditAfter = toResponse(lead);
        auditService.record(AuditAction.LEAD_UPDATED, lead.getId(),
                "Lead \"" + lead.getName() + "\" atualizado", auditBefore, auditAfter);

        return auditAfter;
    }

    @Transactional
    public void deleteLead(UUID id, AuthenticatedUser actor) {
        Lead lead = findOwned(id, actor);
        LeadResponse auditBefore = toResponse(lead);
        leadJpaRepository.delete(lead);
        auditService.record(AuditAction.LEAD_DELETED, id,
                "Lead \"" + lead.getName() + "\" excluído", auditBefore, null);
    }

    @Transactional
    public LeadNoteResponse addNote(UUID leadId, AddNoteRequest request, AuthenticatedUser actor) {
        Lead lead = findOwned(leadId, actor);

        LeadNote note = new LeadNote();
        note.setTenantId(actor.tenantId());
        note.setLeadId(lead.getId());
        note.setAuthorUserId(actor.userId());
        note.setContent(request.content());
        note = leadNoteJpaRepository.save(note);

        logActivity(lead, LeadActivityType.NOTE_ADDED, "Nota adicionada", actor);

        return toNoteResponse(note, Map.of(actor.userId(), actor.name()));
    }

    @Transactional
    public LeadResponse addTag(UUID leadId, UUID tagId, AuthenticatedUser actor) {
        Lead lead = findOwned(leadId, actor);
        Tag tag = tagService.requireOwned(tagId, actor);
        lead.getTags().add(tag);
        lead = leadJpaRepository.save(lead);
        logActivity(lead, LeadActivityType.TAG_ADDED, "Etiqueta \"" + tag.getName() + "\" adicionada", actor);
        return toResponse(lead);
    }

    @Transactional
    public LeadResponse removeTag(UUID leadId, UUID tagId, AuthenticatedUser actor) {
        Lead lead = findOwned(leadId, actor);
        Tag tag = tagService.requireOwned(tagId, actor);
        lead.getTags().removeIf(t -> t.getId().equals(tagId));
        lead = leadJpaRepository.save(lead);
        logActivity(lead, LeadActivityType.TAG_REMOVED, "Etiqueta \"" + tag.getName() + "\" removida", actor);
        return toResponse(lead);
    }

    @Transactional
    public AttachmentResponse uploadAttachment(UUID leadId, MultipartFile file, AuthenticatedUser actor) {
        Lead lead = findOwned(leadId, actor);
        var attachment = attachmentService.uploadForLead(lead, file, actor);
        logActivity(lead, LeadActivityType.ATTACHMENT_ADDED, "Anexo \"" + attachment.getFileName() + "\" adicionado", actor);
        return attachmentService.toResponse(attachment);
    }

    @Transactional
    public LeadResponse mergeLeads(UUID sourceId, UUID targetId, AuthenticatedUser actor) {
        if (sourceId.equals(targetId)) {
            throw new BusinessException("Não é possível mesclar um lead com ele mesmo");
        }
        Lead source = findOwned(sourceId, actor);
        Lead target = findOwned(targetId, actor);

        leadNoteJpaRepository.findAllByLeadIdOrderByCreatedAtDesc(source.getId())
                .forEach(note -> note.setLeadId(target.getId()));
        attachmentService.reassignLead(source.getId(), target.getId());

        target.getTags().addAll(source.getTags());
        leadJpaRepository.save(target);

        source.setStatus(LeadStatus.MERGED);
        source.setMergedIntoId(target.getId());
        leadJpaRepository.save(source);

        logActivity(target, LeadActivityType.MERGED, "Lead mesclado de \"" + source.getName() + "\"", actor);

        auditService.record(AuditAction.LEAD_MERGED, target.getId(),
                "Lead \"" + source.getName() + "\" mesclado em \"" + target.getName() + "\"",
                java.util.Map.of("mergedFromLeadId", source.getId().toString(), "mergedFromName", source.getName()),
                java.util.Map.of("targetLeadId", target.getId().toString()));

        return toResponse(target);
    }

    @Transactional
    public LeadResponse moveToStage(UUID leadId, MoveLeadStageRequest request, AuthenticatedUser actor) {
        Lead lead = findOwned(leadId, actor);
        PipelineStage stage = pipelineStageJpaRepository.findByIdAndTenantId(request.stageId(), actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Etapa do pipeline não encontrada"));

        UUID previousStageId = lead.getPipelineStageId();
        LeadResponse auditBefore = toResponse(lead);
        lead.setPipelineStageId(stage.getId());
        lead.setStagePosition(request.position());
        lead.setUpdatedAt(Instant.now());

        if (stage.isWon()) {
            lead.setStatus(LeadStatus.WON);
        } else if (stage.isLost()) {
            lead.setStatus(LeadStatus.LOST);
        } else if (lead.getStatus() == LeadStatus.WON || lead.getStatus() == LeadStatus.LOST) {
            lead.setStatus(LeadStatus.IN_PROGRESS);
        }

        lead = leadJpaRepository.save(lead);

        if (!stage.getId().equals(previousStageId)) {
            logActivity(lead, LeadActivityType.STAGE_CHANGED, "Lead movido para a etapa \"" + stage.getName() + "\"", actor);
            automationTriggerPublisher.publish(new AutomationTriggerMessage(actor.tenantId(), AutomationTriggerType.PIPELINE_STAGE_CHANGED, lead.getId()));
            if (stage.isWon()) {
                automationTriggerPublisher.publish(new AutomationTriggerMessage(actor.tenantId(), AutomationTriggerType.LEAD_WON, lead.getId()));
            } else if (stage.isLost()) {
                automationTriggerPublisher.publish(new AutomationTriggerMessage(actor.tenantId(), AutomationTriggerType.LEAD_LOST, lead.getId()));
            }
            auditService.record(AuditAction.LEAD_STAGE_CHANGED, lead.getId(),
                    "Lead \"" + lead.getName() + "\" movido para \"" + stage.getName() + "\"", auditBefore, toResponse(lead));
        }
        broadcastPipelineEvent(actor.tenantId(), "stage-changed", lead.getId());
        return toResponse(lead);
    }

    @Transactional
    public LeadResponse assignAgent(UUID leadId, AssignLeadRequest request, AuthenticatedUser actor) {
        Lead lead = findOwned(leadId, actor);
        userJpaRepository.findByIdAndTenantId(request.userId(), actor.tenantId())
                .orElseThrow(() -> new BusinessException("Usuário informado não pertence ao seu tenant"));

        LeadResponse auditBefore = toResponse(lead);
        lead.setResponsibleUserId(request.userId());
        lead.setUpdatedAt(Instant.now());
        lead = leadJpaRepository.save(lead);
        logActivity(lead, LeadActivityType.TRANSFERRED, "Lead transferido manualmente", actor);
        notifyAssignment(lead, request.userId(), "Lead transferido para você");
        broadcastPipelineEvent(actor.tenantId(), "lead-assigned", lead.getId());
        LeadResponse auditAfter = toResponse(lead);
        auditService.record(AuditAction.LEAD_REASSIGNED, lead.getId(),
                "Lead \"" + lead.getName() + "\" transferido manualmente", auditBefore, auditAfter);
        return auditAfter;
    }

    @Transactional
    public LeadResponse redistribute(UUID leadId, AuthenticatedUser actor) {
        Lead lead = findOwned(leadId, actor);
        LeadDistributionEngine.Decision decision = distributionEngine.selectAgent(lead, actor.tenantId())
                .orElseThrow(() -> new BusinessException("Nenhuma regra de distribuição ativa encontrou um corretor elegível"));

        lead.setResponsibleUserId(decision.userId());
        lead.setDistributedAt(Instant.now());
        lead.setDistributionRuleId(decision.ruleId());
        lead.setUpdatedAt(Instant.now());
        lead = leadJpaRepository.save(lead);
        logActivity(lead, LeadActivityType.AUTO_ASSIGNED, "Lead redistribuído automaticamente", actor);
        notifyAssignment(lead, decision.userId(), "Lead redistribuído para você");
        broadcastPipelineEvent(actor.tenantId(), "lead-assigned", lead.getId());
        return toResponse(lead);
    }

    /**
     * Variante de {@link #moveToStage} para o motor de automações (Fase 10),
     * que roda fora de um request HTTP — sem {@link AuthenticatedUser}, no
     * mesmo espírito de {@code TaskService#createSystemTask}. Deliberadamente
     * NÃO republica gatilhos de automação (PIPELINE_STAGE_CHANGED/LEAD_WON/
     * LEAD_LOST): evita que uma ação de automação dispare outra automação em
     * cadeia sem limite nesta primeira versão do motor.
     */
    @Transactional
    public void systemMoveToStage(UUID tenantId, UUID leadId, UUID stageId) {
        Lead lead = leadJpaRepository.findByIdAndTenantId(leadId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Lead não encontrado"));
        PipelineStage stage = pipelineStageJpaRepository.findByIdAndTenantId(stageId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Etapa do pipeline não encontrada"));

        UUID previousStageId = lead.getPipelineStageId();
        lead.setPipelineStageId(stage.getId());
        lead.setUpdatedAt(Instant.now());
        if (stage.isWon()) {
            lead.setStatus(LeadStatus.WON);
        } else if (stage.isLost()) {
            lead.setStatus(LeadStatus.LOST);
        } else if (lead.getStatus() == LeadStatus.WON || lead.getStatus() == LeadStatus.LOST) {
            lead.setStatus(LeadStatus.IN_PROGRESS);
        }
        lead = leadJpaRepository.save(lead);

        if (!stage.getId().equals(previousStageId)) {
            logSystemActivity(lead, LeadActivityType.STAGE_CHANGED, "Lead movido automaticamente para a etapa \"" + stage.getName() + "\" por automação");
        }
        broadcastPipelineEvent(tenantId, "stage-changed", lead.getId());
    }

    /** Variante de {@link #assignAgent} para o motor de automações — ver {@link #systemMoveToStage}. */
    @Transactional
    public void systemAssignAgent(UUID tenantId, UUID leadId, UUID userId) {
        Lead lead = leadJpaRepository.findByIdAndTenantId(leadId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Lead não encontrado"));
        User user = userJpaRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> new BusinessException("Usuário informado não pertence ao tenant"));

        lead.setResponsibleUserId(user.getId());
        lead.setUpdatedAt(Instant.now());
        lead = leadJpaRepository.save(lead);
        logSystemActivity(lead, LeadActivityType.TRANSFERRED, "Lead transferido automaticamente por automação");
        notifyAssignment(lead, user.getId(), "Lead atribuído a você por automação");
        broadcastPipelineEvent(tenantId, "lead-assigned", lead.getId());
    }

    /** Variante de {@link #addTag} para o motor de automações — ver {@link #systemMoveToStage}. */
    @Transactional
    public void systemAddTag(UUID tenantId, UUID leadId, UUID tagId) {
        Lead lead = leadJpaRepository.findByIdAndTenantId(leadId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Lead não encontrado"));
        Tag tag = tagService.requireOwnedByTenant(tenantId, tagId);
        lead.getTags().add(tag);
        lead = leadJpaRepository.save(lead);
        logSystemActivity(lead, LeadActivityType.TAG_ADDED, "Etiqueta \"" + tag.getName() + "\" adicionada por automação");
    }

    private void logSystemActivity(Lead lead, LeadActivityType type, String description) {
        LeadActivity activity = new LeadActivity();
        activity.setTenantId(lead.getTenantId());
        activity.setLeadId(lead.getId());
        activity.setType(type);
        activity.setDescription(description);
        leadActivityJpaRepository.save(activity);
    }

    @Transactional(readOnly = true)
    public PipelineBoardResponse getBoard(AuthenticatedUser actor) {
        List<PipelineStage> stages = pipelineStageJpaRepository.findAllByTenantIdOrderByPositionAsc(actor.tenantId());
        Specification<Lead> spec = buildFilter(actor.tenantId(), null, null, null, null, null);
        List<Lead> leads = leadJpaRepository.findAll(spec).stream()
                .filter(lead -> lead.getStatus() != LeadStatus.MERGED)
                .sorted(Comparator.comparing(Lead::getStagePosition, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        Map<UUID, List<LeadResponse>> leadsByStage = toResponses(leads).stream()
                .collect(Collectors.groupingBy(LeadResponse::pipelineStageId, LinkedHashMap::new, Collectors.toList()));

        List<PipelineBoardResponse.Column> columns = stages.stream()
                .map(stage -> new PipelineBoardResponse.Column(
                        stage.getId(), stage.getName(), stage.getPosition(), stage.getColor(),
                        stage.isDefault(), stage.isWon(), stage.isLost(),
                        leadsByStage.getOrDefault(stage.getId(), List.of())))
                .toList();

        return new PipelineBoardResponse(columns);
    }

    private Lead findOwned(UUID id, AuthenticatedUser actor) {
        return leadJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Lead não encontrado"));
    }

    private void applyRequest(Lead lead, LeadRequest request, AuthenticatedUser actor) {
        lead.setName(request.name());
        lead.setEmail(request.email());
        lead.setPhone(request.phone());
        lead.setSource(request.source());
        lead.setChannel(request.channel());
        lead.setStatus(request.status() != null ? request.status() : (lead.getStatus() != null ? lead.getStatus() : LeadStatus.NEW));
        lead.setInterest(request.interest());
        lead.setCity(request.city());
        lead.setState(request.state());
        lead.setPriceRangeMin(request.priceRangeMin());
        lead.setPriceRangeMax(request.priceRangeMax());
        lead.setPropertyTypeInterest(request.propertyTypeInterest());
        lead.setBedroomsInterest(request.bedroomsInterest());
        lead.setScore(request.score());
        lead.setLossReason(request.lossReason());
        lead.setLastContactAt(request.lastContactAt());
        lead.setNextContactAt(request.nextContactAt());

        if (request.responsibleUserId() != null) {
            userJpaRepository.findByIdAndTenantId(request.responsibleUserId(), actor.tenantId())
                    .orElseThrow(() -> new BusinessException("Responsável informado não pertence ao seu tenant"));
        }
        lead.setResponsibleUserId(request.responsibleUserId());

        if (request.clientId() != null) {
            clientService.requireOwned(request.clientId(), actor);
        }
        lead.setClientId(request.clientId());

        if (request.propertyId() != null) {
            propertyService.requireOwned(request.propertyId(), actor);
        }
        lead.setPropertyId(request.propertyId());

        if (request.pipelineStageId() != null) {
            PipelineStage stage = pipelineStageJpaRepository.findByIdAndTenantId(request.pipelineStageId(), actor.tenantId())
                    .orElseThrow(() -> new BusinessException("Etapa informada não pertence ao seu tenant"));
            lead.setPipelineStageId(stage.getId());
        }
    }

    private void logActivity(Lead lead, LeadActivityType type, String description, AuthenticatedUser actor) {
        LeadActivity activity = new LeadActivity();
        activity.setTenantId(lead.getTenantId());
        activity.setLeadId(lead.getId());
        activity.setType(type);
        activity.setDescription(description);
        activity.setActorUserId(actor.userId());
        leadActivityJpaRepository.save(activity);
    }

    private Specification<Lead> buildFilter(UUID tenantId, LeadStatus status, LeadSource source,
                                              UUID responsibleUserId, String city, String search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (source != null) predicates.add(cb.equal(root.get("source"), source));
            if (responsibleUserId != null) predicates.add(cb.equal(root.get("responsibleUserId"), responsibleUserId));
            if (city != null && !city.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("city")), "%" + city.toLowerCase() + "%"));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern),
                        cb.like(cb.lower(root.get("phone")), pattern)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private List<LeadResponse> toResponses(List<Lead> leads) {
        Set<UUID> userIds = new java.util.HashSet<>();
        leads.forEach(lead -> {
            if (lead.getResponsibleUserId() != null) userIds.add(lead.getResponsibleUserId());
            if (lead.getAiSuggestedAgentUserId() != null) userIds.add(lead.getAiSuggestedAgentUserId());
        });
        Set<UUID> clientIds = leads.stream().map(Lead::getClientId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<UUID> propertyIds = leads.stream().map(Lead::getPropertyId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<UUID, String> userNames = userJpaRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName));
        Map<UUID, String> clientNames = clientJpaRepository.findAllById(clientIds).stream()
                .collect(Collectors.toMap(Client::getId, Client::getName));
        Map<UUID, String> propertyTitles = propertyJpaRepository.findAllById(propertyIds).stream()
                .collect(Collectors.toMap(Property::getId, Property::getTitle));

        return leads.stream().map(lead -> toResponse(lead, userNames, clientNames, propertyTitles)).toList();
    }

    private LeadResponse toResponse(Lead lead) {
        Set<UUID> userIds = new java.util.HashSet<>();
        if (lead.getResponsibleUserId() != null) userIds.add(lead.getResponsibleUserId());
        if (lead.getAiSuggestedAgentUserId() != null) userIds.add(lead.getAiSuggestedAgentUserId());
        Map<UUID, String> userNames = userJpaRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName));
        Map<UUID, String> clientNames = lead.getClientId() == null ? Map.of()
                : clientJpaRepository.findById(lead.getClientId())
                        .map(c -> Map.of(c.getId(), c.getName())).orElse(Map.of());
        Map<UUID, String> propertyTitles = lead.getPropertyId() == null ? Map.of()
                : propertyJpaRepository.findById(lead.getPropertyId())
                        .map(p -> Map.of(p.getId(), p.getTitle())).orElse(Map.of());
        return toResponse(lead, userNames, clientNames, propertyTitles);
    }

    private LeadResponse toResponse(Lead lead, Map<UUID, String> userNames, Map<UUID, String> clientNames,
                                     Map<UUID, String> propertyTitles) {
        EntityRef responsible = lead.getResponsibleUserId() == null ? null
                : new EntityRef(lead.getResponsibleUserId(), userNames.get(lead.getResponsibleUserId()));
        EntityRef client = lead.getClientId() == null ? null
                : new EntityRef(lead.getClientId(), clientNames.get(lead.getClientId()));
        EntityRef property = lead.getPropertyId() == null ? null
                : new EntityRef(lead.getPropertyId(), propertyTitles.get(lead.getPropertyId()));

        List<TagResponse> tags = lead.getTags().stream()
                .map(tag -> new TagResponse(tag.getId(), tag.getName(), tag.getColor()))
                .sorted(Comparator.comparing(TagResponse::name))
                .toList();

        EntityRef aiSuggestedAgent = lead.getAiSuggestedAgentUserId() == null ? null
                : new EntityRef(lead.getAiSuggestedAgentUserId(), userNames.get(lead.getAiSuggestedAgentUserId()));

        return new LeadResponse(
                lead.getId(), lead.getName(), lead.getEmail(), lead.getPhone(), lead.getSource(), lead.getChannel(),
                lead.getStatus(), responsible, client, property, lead.getInterest(), lead.getCity(), lead.getState(),
                lead.getPriceRangeMin(), lead.getPriceRangeMax(), lead.getPropertyTypeInterest(), lead.getBedroomsInterest(),
                lead.getScore(), lead.getAiSellChancePercent(), lead.getAiScoreReasoning(), aiSuggestedAgent,
                lead.getAiSuggestedAgentReasoning(), lead.getAiAnalyzedAt(),
                lead.getLossReason(), lead.getMergedIntoId(), lead.getLastContactAt(), lead.getNextContactAt(),
                lead.getPipelineStageId(), lead.getStagePosition(), lead.getDistributedAt(),
                tags, lead.getCreatedAt(), lead.getUpdatedAt());
    }

    private List<LeadNoteResponse> buildNoteResponses(Lead lead) {
        List<LeadNote> notes = leadNoteJpaRepository.findAllByLeadIdOrderByCreatedAtDesc(lead.getId());
        Map<UUID, String> authorNames = userJpaRepository.findAllById(
                notes.stream().map(LeadNote::getAuthorUserId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(User::getId, User::getName));
        return notes.stream().map(note -> toNoteResponse(note, authorNames)).toList();
    }

    private LeadNoteResponse toNoteResponse(LeadNote note, Map<UUID, String> authorNames) {
        return new LeadNoteResponse(
                note.getId(), note.getContent(),
                new EntityRef(note.getAuthorUserId(), authorNames.get(note.getAuthorUserId())),
                note.getCreatedAt());
    }

    private List<LeadActivityResponse> buildActivityResponses(Lead lead) {
        List<LeadActivity> activities = leadActivityJpaRepository.findAllByLeadIdOrderByCreatedAtDesc(lead.getId());
        Set<UUID> actorIds = activities.stream().map(LeadActivity::getActorUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> actorNames = userJpaRepository.findAllById(actorIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName));
        return activities.stream()
                .map(activity -> new LeadActivityResponse(
                        activity.getId(), activity.getType(), activity.getDescription(),
                        activity.getActorUserId() == null ? null : new EntityRef(activity.getActorUserId(), actorNames.get(activity.getActorUserId())),
                        activity.getCreatedAt()))
                .toList();
    }
}

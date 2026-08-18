package com.crmimobiliario.application.pipeline;

import com.crmimobiliario.domain.pipeline.PipelineStage;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.PipelineStageJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PipelineStageService {

    private final PipelineStageJpaRepository pipelineStageJpaRepository;
    private final LeadJpaRepository leadJpaRepository;

    @Transactional(readOnly = true)
    public List<PipelineStageResponse> list(AuthenticatedUser actor) {
        return pipelineStageJpaRepository.findAllByTenantIdOrderByPositionAsc(actor.tenantId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public PipelineStageResponse create(PipelineStageRequest request, AuthenticatedUser actor) {
        PipelineStage stage = new PipelineStage();
        stage.setTenantId(actor.tenantId());
        applyRequest(stage, request);
        stage.setPosition(pipelineStageJpaRepository.findAllByTenantIdOrderByPositionAsc(actor.tenantId()).size());
        if (Boolean.TRUE.equals(request.isDefault())) {
            clearExistingDefault(actor.tenantId());
            stage.setDefault(true);
        }
        return toResponse(pipelineStageJpaRepository.save(stage));
    }

    @Transactional
    public PipelineStageResponse update(UUID id, PipelineStageRequest request, AuthenticatedUser actor) {
        PipelineStage stage = findOwned(id, actor);
        applyRequest(stage, request);
        stage.setUpdatedAt(Instant.now());
        if (Boolean.TRUE.equals(request.isDefault())) {
            clearExistingDefault(actor.tenantId());
            stage.setDefault(true);
        } else if (Boolean.FALSE.equals(request.isDefault())) {
            stage.setDefault(false);
        }
        return toResponse(pipelineStageJpaRepository.save(stage));
    }

    @Transactional
    public void reorder(ReorderRequest request, AuthenticatedUser actor) {
        List<PipelineStage> stages = pipelineStageJpaRepository.findAllByTenantIdOrderByPositionAsc(actor.tenantId());
        Map<UUID, PipelineStage> byId = stages.stream().collect(Collectors.toMap(PipelineStage::getId, s -> s));
        if (!byId.keySet().equals(new HashSet<>(request.orderedIds())) || request.orderedIds().size() != stages.size()) {
            throw new BusinessException("A lista de reordenação deve conter todas as etapas do pipeline, sem repetições");
        }
        List<UUID> orderedIds = request.orderedIds();
        for (int i = 0; i < orderedIds.size(); i++) {
            PipelineStage stage = byId.get(orderedIds.get(i));
            stage.setPosition(i);
            pipelineStageJpaRepository.save(stage);
        }
    }

    @Transactional
    public void delete(UUID id, UUID targetStageId, AuthenticatedUser actor) {
        PipelineStage stage = findOwned(id, actor);
        if (pipelineStageJpaRepository.countByTenantId(actor.tenantId()) <= 1) {
            throw new BusinessException("O pipeline precisa ter ao menos uma etapa");
        }
        if (targetStageId == null) {
            throw new BusinessException("Informe uma etapa de destino para os leads desta etapa");
        }
        PipelineStage target = findOwned(targetStageId, actor);
        if (target.getId().equals(stage.getId())) {
            throw new BusinessException("A etapa de destino deve ser diferente da etapa removida");
        }
        leadJpaRepository.reassignStage(actor.tenantId(), stage.getId(), target.getId());
        pipelineStageJpaRepository.delete(stage);
    }

    private void clearExistingDefault(UUID tenantId) {
        pipelineStageJpaRepository.findByTenantIdAndIsDefaultTrue(tenantId)
                .ifPresent(existing -> {
                    existing.setDefault(false);
                    pipelineStageJpaRepository.save(existing);
                });
    }

    private PipelineStage findOwned(UUID id, AuthenticatedUser actor) {
        return pipelineStageJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Etapa do pipeline não encontrada"));
    }

    private void applyRequest(PipelineStage stage, PipelineStageRequest request) {
        stage.setName(request.name());
        stage.setColor(request.color() != null && !request.color().isBlank() ? request.color() : "#6b7280");
        stage.setWon(Boolean.TRUE.equals(request.isWon()));
        stage.setLost(Boolean.TRUE.equals(request.isLost()));
    }

    private PipelineStageResponse toResponse(PipelineStage stage) {
        return new PipelineStageResponse(
                stage.getId(), stage.getName(), stage.getPosition(), stage.getColor(),
                stage.isDefault(), stage.isWon(), stage.isLost());
    }
}

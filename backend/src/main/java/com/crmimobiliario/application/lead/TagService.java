package com.crmimobiliario.application.lead;

import com.crmimobiliario.domain.lead.Tag;
import com.crmimobiliario.infrastructure.persistence.TagJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.ConflictException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TagService {

    private final TagJpaRepository tagJpaRepository;

    @Transactional(readOnly = true)
    public List<TagResponse> listTags(AuthenticatedUser actor) {
        return tagJpaRepository.findAllByTenantId(actor.tenantId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public TagResponse createTag(TagRequest request, AuthenticatedUser actor) {
        if (tagJpaRepository.findByTenantIdAndNameIgnoreCase(actor.tenantId(), request.name()).isPresent()) {
            throw new ConflictException("Já existe uma etiqueta com esse nome");
        }
        Tag tag = new Tag();
        tag.setTenantId(actor.tenantId());
        tag.setName(request.name());
        tag.setColor(request.color() != null ? request.color() : "#6b7280");
        return toResponse(tagJpaRepository.save(tag));
    }

    @Transactional
    public void deleteTag(UUID id, AuthenticatedUser actor) {
        Tag tag = tagJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Etiqueta não encontrada"));
        tagJpaRepository.delete(tag);
    }

    Tag requireOwned(UUID id, AuthenticatedUser actor) {
        return tagJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Etiqueta não encontrada"));
    }

    /** Mesma checagem de {@link #requireOwned}, para chamadores sem AuthenticatedUser (ex.: AutomationActionExecutor). */
    Tag requireOwnedByTenant(UUID tenantId, UUID id) {
        return tagJpaRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Etiqueta não encontrada"));
    }

    private TagResponse toResponse(Tag tag) {
        return new TagResponse(tag.getId(), tag.getName(), tag.getColor());
    }
}

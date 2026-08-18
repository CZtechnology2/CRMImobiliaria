package com.crmimobiliario.application.attachment;

import com.crmimobiliario.domain.attachment.Attachment;
import com.crmimobiliario.domain.attachment.MediaType;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.property.Property;
import com.crmimobiliario.infrastructure.persistence.AttachmentJpaRepository;
import com.crmimobiliario.infrastructure.storage.FileStorageService;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * CRUD de arquivos enviados. Não valida se o lead/imóvel pertence ao tenant
 * do usuário — isso é responsabilidade de quem chama (LeadService,
 * PropertyService), que só obtém a entidade dona via seu próprio
 * findOwned/requireOwned antes de repassar para cá.
 */
@Service
@RequiredArgsConstructor
public class AttachmentService {

    private static final long MAX_FILE_SIZE_BYTES = 20L * 1024 * 1024;

    private final AttachmentJpaRepository attachmentJpaRepository;
    private final FileStorageService fileStorageService;

    @Transactional
    public Attachment uploadForLead(Lead lead, MultipartFile file, AuthenticatedUser actor) {
        return upload(file, actor, attachment -> attachment.setLeadId(lead.getId()), MediaType.DOCUMENT, null);
    }

    @Transactional
    public Attachment uploadForProperty(Property property, MultipartFile file, MediaType mediaType, AuthenticatedUser actor) {
        int nextPosition = attachmentJpaRepository.findAllByPropertyIdOrderByPositionAscCreatedAtAsc(property.getId()).size();
        return upload(file, actor, attachment -> attachment.setPropertyId(property.getId()), mediaType, nextPosition);
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> listForLead(Lead lead) {
        return attachmentJpaRepository.findAllByLeadIdOrderByCreatedAtDesc(lead.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> listForProperty(Property property) {
        return attachmentJpaRepository.findAllByPropertyIdOrderByPositionAscCreatedAtAsc(property.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    public record DownloadableFile(Resource resource, Attachment attachment) {
    }

    @Transactional(readOnly = true)
    public DownloadableFile download(UUID id, AuthenticatedUser actor) {
        Attachment attachment = findOwned(id, actor);
        return new DownloadableFile(fileStorageService.load(attachment.getStoragePath()), attachment);
    }

    /** Usado pelo LeadService ao mesclar dois leads: reatribui os anexos do lead duplicado ao lead canônico. */
    @Transactional
    public void reassignLead(UUID sourceLeadId, UUID targetLeadId) {
        attachmentJpaRepository.findAllByLeadIdOrderByCreatedAtDesc(sourceLeadId)
                .forEach(attachment -> attachment.setLeadId(targetLeadId));
    }

    @Transactional
    public void delete(UUID id, AuthenticatedUser actor) {
        Attachment attachment = findOwned(id, actor);
        fileStorageService.delete(attachment.getStoragePath());
        attachmentJpaRepository.delete(attachment);
    }

    private Attachment findOwned(UUID id, AuthenticatedUser actor) {
        return attachmentJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Anexo não encontrado"));
    }

    private Attachment upload(MultipartFile file, AuthenticatedUser actor, java.util.function.Consumer<Attachment> ownerSetter,
                               MediaType mediaType, Integer position) {
        if (file.isEmpty()) {
            throw new BusinessException("Envie um arquivo válido");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BusinessException("Arquivo excede o limite de 20MB");
        }

        String storagePath = fileStorageService.store(actor.tenantId(), file);

        Attachment attachment = new Attachment();
        attachment.setTenantId(actor.tenantId());
        ownerSetter.accept(attachment);
        attachment.setFileName(file.getOriginalFilename() != null ? file.getOriginalFilename() : "arquivo");
        attachment.setContentType(file.getContentType() != null ? file.getContentType() : "application/octet-stream");
        attachment.setSizeBytes(file.getSize());
        attachment.setStoragePath(storagePath);
        attachment.setMediaType(mediaType);
        attachment.setPosition(position);
        attachment.setUploadedByUserId(actor.userId());

        return attachmentJpaRepository.save(attachment);
    }

    public AttachmentResponse toResponse(Attachment attachment) {
        return new AttachmentResponse(
                attachment.getId(),
                attachment.getFileName(),
                attachment.getContentType(),
                attachment.getSizeBytes(),
                attachment.getMediaType(),
                attachment.getPosition(),
                "/api/v1/attachments/" + attachment.getId() + "/download",
                attachment.getCreatedAt());
    }
}

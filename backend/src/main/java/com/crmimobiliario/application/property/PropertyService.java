package com.crmimobiliario.application.property;

import com.crmimobiliario.application.attachment.AttachmentResponse;
import com.crmimobiliario.application.attachment.AttachmentService;
import com.crmimobiliario.domain.attachment.MediaType;
import com.crmimobiliario.domain.property.Property;
import com.crmimobiliario.domain.property.PropertyStatus;
import com.crmimobiliario.domain.property.PropertyType;
import com.crmimobiliario.infrastructure.persistence.PropertyJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PropertyService {

    private final PropertyJpaRepository propertyJpaRepository;
    private final PropertyMapper propertyMapper;
    private final AttachmentService attachmentService;

    @Transactional(readOnly = true)
    public List<PropertyResponse> listProperties(AuthenticatedUser actor, PropertyStatus status, PropertyType type,
                                                   String city, String search) {
        Specification<Property> spec = buildFilter(actor.tenantId(), status, type, city, search);
        return propertyJpaRepository.findAll(spec).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PropertyResponse getProperty(UUID id, AuthenticatedUser actor) {
        return toResponse(findOwned(id, actor));
    }

    @Transactional
    public PropertyResponse createProperty(PropertyRequest request, AuthenticatedUser actor) {
        Property property = new Property();
        property.setTenantId(actor.tenantId());
        applyRequest(property, request);
        return toResponse(propertyJpaRepository.save(property));
    }

    @Transactional
    public PropertyResponse updateProperty(UUID id, PropertyRequest request, AuthenticatedUser actor) {
        Property property = findOwned(id, actor);
        applyRequest(property, request);
        property.setUpdatedAt(Instant.now());
        return toResponse(propertyJpaRepository.save(property));
    }

    @Transactional
    public void deleteProperty(UUID id, AuthenticatedUser actor) {
        propertyJpaRepository.delete(findOwned(id, actor));
    }

    @Transactional
    public AttachmentResponse uploadMedia(UUID id, MultipartFile file, MediaType mediaType, AuthenticatedUser actor) {
        Property property = findOwned(id, actor);
        return attachmentService.toResponse(attachmentService.uploadForProperty(property, file, mediaType, actor));
    }

    /** Usado pelo LeadService para validar um propertyId antes de vincular ao lead. */
    @Transactional(readOnly = true)
    public Property requireOwned(UUID id, AuthenticatedUser actor) {
        return findOwned(id, actor);
    }

    /**
     * Candidatos determinísticos de imóveis para a IA ranquear/mencionar
     * (LeadAiInsightProcessor e ConversationAgentProcessor) — nunca a IA
     * escolhe livremente no banco, só entre o que essa busca já filtrou.
     * {@code minBedrooms} usa {@code >=}, não igualdade exata: quem quer 2
     * quartos também deve ver opções de 3.
     */
    @Transactional(readOnly = true)
    public List<Property> findAiCandidates(UUID tenantId, String city, PropertyType type,
                                            BigDecimal priceMin, BigDecimal priceMax,
                                            Integer minBedrooms, int limit) {
        Specification<Property> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            predicates.add(cb.equal(root.get("status"), PropertyStatus.AVAILABLE));
            if (city != null && !city.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("addressCity")), "%" + city.toLowerCase() + "%"));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (priceMax != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), priceMax.multiply(BigDecimal.valueOf(1.15))));
            }
            if (priceMin != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), priceMin.multiply(BigDecimal.valueOf(0.85))));
            }
            if (minBedrooms != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("bedrooms"), minBedrooms));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return propertyJpaRepository.findAll(spec, PageRequest.of(0, limit)).getContent();
    }

    private Property findOwned(UUID id, AuthenticatedUser actor) {
        return propertyJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Imóvel não encontrado"));
    }

    private PropertyResponse toResponse(Property property) {
        return propertyMapper.toResponse(property, attachmentService.listForProperty(property));
    }

    private void applyRequest(Property property, PropertyRequest request) {
        property.setTitle(request.title());
        property.setDescription(request.description());
        property.setType(request.type());
        property.setStatus(request.status() != null ? request.status() : PropertyStatus.AVAILABLE);
        property.setPrice(request.price());
        property.setCondominiumFee(request.condominiumFee());
        property.setIptu(request.iptu());
        property.setBedrooms(request.bedrooms());
        property.setBathrooms(request.bathrooms());
        property.setParkingSpots(request.parkingSpots());
        property.setAreaM2(request.areaM2());
        property.setAddressStreet(request.addressStreet());
        property.setAddressNumber(request.addressNumber());
        property.setAddressNeighborhood(request.addressNeighborhood());
        property.setAddressCity(request.addressCity());
        property.setAddressState(request.addressState());
        property.setAddressZipCode(request.addressZipCode());
    }

    private Specification<Property> buildFilter(UUID tenantId, PropertyStatus status, PropertyType type, String city, String search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (type != null) predicates.add(cb.equal(root.get("type"), type));
            if (city != null && !city.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("addressCity")), "%" + city.toLowerCase() + "%"));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("title")), pattern));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}

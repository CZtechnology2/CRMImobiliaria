package com.crmimobiliario.presentation.property;

import com.crmimobiliario.application.attachment.AttachmentResponse;
import com.crmimobiliario.application.property.PropertyRequest;
import com.crmimobiliario.application.property.PropertyResponse;
import com.crmimobiliario.application.property.PropertyService;
import com.crmimobiliario.domain.attachment.MediaType;
import com.crmimobiliario.domain.property.PropertyStatus;
import com.crmimobiliario.domain.property.PropertyType;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/properties")
@RequiredArgsConstructor
@Tag(name = "Imóveis")
public class PropertyController {

    private final PropertyService propertyService;

    @GetMapping
    @PreAuthorize("hasAuthority('PROPERTY_VIEW')")
    public List<PropertyResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) PropertyStatus status,
            @RequestParam(required = false) PropertyType type,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String search) {
        return propertyService.listProperties(actor, status, type, city, search);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PROPERTY_VIEW')")
    public PropertyResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return propertyService.getProperty(id, actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PROPERTY_CREATE')")
    public ResponseEntity<PropertyResponse> create(
            @Valid @RequestBody PropertyRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(propertyService.createProperty(request, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PROPERTY_UPDATE')")
    public PropertyResponse update(
            @PathVariable UUID id, @Valid @RequestBody PropertyRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return propertyService.updateProperty(id, request, actor);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('PROPERTY_DELETE')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        propertyService.deleteProperty(id, actor);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/media")
    @PreAuthorize("hasAuthority('PROPERTY_UPDATE')")
    public ResponseEntity<AttachmentResponse> uploadMedia(
            @PathVariable UUID id,
            @RequestParam MultipartFile file,
            @RequestParam(defaultValue = "PHOTO") MediaType mediaType,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(propertyService.uploadMedia(id, file, mediaType, actor));
    }
}

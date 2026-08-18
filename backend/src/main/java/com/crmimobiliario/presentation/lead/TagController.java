package com.crmimobiliario.presentation.lead;

import com.crmimobiliario.application.lead.TagRequest;
import com.crmimobiliario.application.lead.TagResponse;
import com.crmimobiliario.application.lead.TagService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tags")
@RequiredArgsConstructor
@Tag(name = "Etiquetas")
public class TagController {

    private final TagService tagService;

    @GetMapping
    @PreAuthorize("hasAuthority('LEAD_VIEW')")
    public List<TagResponse> list(@AuthenticationPrincipal AuthenticatedUser actor) {
        return tagService.listTags(actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('LEAD_UPDATE')")
    public ResponseEntity<TagResponse> create(
            @Valid @RequestBody TagRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tagService.createTag(request, actor));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('LEAD_UPDATE')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        tagService.deleteTag(id, actor);
        return ResponseEntity.noContent().build();
    }
}

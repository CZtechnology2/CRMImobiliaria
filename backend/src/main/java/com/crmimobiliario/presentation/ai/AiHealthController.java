package com.crmimobiliario.presentation.ai;

import com.crmimobiliario.application.ai.AiHealthResponse;
import com.crmimobiliario.application.ai.AiHealthService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/integrations/ai")
@RequiredArgsConstructor
@Tag(name = "Integrações", description = "Checagem manual do provedor de IA")
public class AiHealthController {

    private final AiHealthService aiHealthService;

    @GetMapping("/health")
    @PreAuthorize("hasAuthority('INTEGRATIONS_MANAGE')")
    public AiHealthResponse health() {
        return aiHealthService.check();
    }
}

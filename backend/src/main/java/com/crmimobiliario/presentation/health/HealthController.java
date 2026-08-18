package com.crmimobiliario.presentation.health;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Health", description = "Verificação de disponibilidade da API")
public class HealthController {

    @GetMapping
    public ResponseEntity<HealthResponse> check() {
        return ResponseEntity.ok(new HealthResponse("UP", "crm-imobiliario-backend", Instant.now()));
    }

    public record HealthResponse(String status, String service, Instant timestamp) {
    }
}

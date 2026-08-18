package com.crmimobiliario.application.lead;

import jakarta.validation.constraints.NotBlank;

public record AddNoteRequest(@NotBlank String content) {
}

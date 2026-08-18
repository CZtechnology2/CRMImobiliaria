package com.crmimobiliario.application.task;

import java.util.UUID;

public record ChecklistItemResponse(UUID id, String text, boolean done, int position) {
}

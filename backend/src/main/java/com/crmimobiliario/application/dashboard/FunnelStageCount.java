package com.crmimobiliario.application.dashboard;

import java.util.UUID;

public record FunnelStageCount(UUID stageId, String stageName, int position, long count) {
}

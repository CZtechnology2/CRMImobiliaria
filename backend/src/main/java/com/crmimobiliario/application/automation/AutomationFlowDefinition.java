package com.crmimobiliario.application.automation;

import java.util.List;

/** Contrato JSON persistido em {@code AutomationFlow.definition} — mesmo shape que o editor visual (parte 2) vai gerar/consumir. */
public record AutomationFlowDefinition(List<AutomationNode> nodes, List<AutomationEdge> edges) {
}

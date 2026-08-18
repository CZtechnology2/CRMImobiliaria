package com.crmimobiliario.application.automation;

/** {@code sourceHandle} é "true"/"false" quando sai de um node CONDITION; nulo nas demais (single-output). */
public record AutomationEdge(String id, String source, String target, String sourceHandle) {
}

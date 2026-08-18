package com.crmimobiliario.application.automation;

import com.crmimobiliario.domain.automation.AutomationNodeType;

import java.util.Map;

/**
 * Um node do grafo (TRIGGER/CONDITION/ACTION). {@code kind} identifica o
 * subtipo — nome de {@link com.crmimobiliario.domain.automation.AutomationTriggerType}
 * para TRIGGER, de {@link com.crmimobiliario.domain.automation.AutomationActionKind}
 * para ACTION, ou nulo para CONDITION. {@code config} é o payload específico
 * do node (ex.: field/operator/value numa condição). {@code position} é só
 * para o editor visual (parte 2) desenhar o canvas — o motor nunca lê esse
 * campo; existe aqui só para não quebrar a desserialização (Jackson rejeita
 * propriedade desconhecida por padrão) quando o editor salva a posição.
 */
public record AutomationNode(String id, AutomationNodeType type, String kind, Map<String, Object> config, AutomationNodePosition position) {
}

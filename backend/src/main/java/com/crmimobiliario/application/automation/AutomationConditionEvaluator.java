package com.crmimobiliario.application.automation;

import com.crmimobiliario.domain.automation.AutomationConditionOperator;
import com.crmimobiliario.shared.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;

/** Avalia um node CONDITION contra o contexto acumulado da execução (config: field/operator/value). */
@Component
public class AutomationConditionEvaluator {

    public boolean evaluate(Map<String, Object> config, Map<String, Object> context) {
        String field = stringOf(config, "field");
        String operatorName = stringOf(config, "operator");
        String value = stringOf(config, "value");
        if (field == null || operatorName == null) {
            throw new BusinessException("Condição sem \"field\" ou \"operator\" configurado");
        }

        AutomationConditionOperator operator;
        try {
            operator = AutomationConditionOperator.valueOf(operatorName);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("Operador de condição desconhecido: " + operatorName);
        }

        Object actualValue = context.get(field);
        String actual = actualValue != null ? actualValue.toString() : null;

        return switch (operator) {
            case EQUALS -> Objects.equals(actual, value);
            case NOT_EQUALS -> !Objects.equals(actual, value);
            case CONTAINS -> actual != null && value != null && actual.toLowerCase().contains(value.toLowerCase());
            case GREATER_THAN -> compareNumeric(actual, value) > 0;
            case LESS_THAN -> compareNumeric(actual, value) < 0;
            case IS_EMPTY -> actual == null || actual.isBlank();
            case IS_NOT_EMPTY -> actual != null && !actual.isBlank();
        };
    }

    private int compareNumeric(String actual, String value) {
        try {
            return Double.compare(Double.parseDouble(actual), Double.parseDouble(value));
        } catch (NumberFormatException | NullPointerException ex) {
            throw new BusinessException("Comparação numérica inválida na condição: \"" + actual + "\" vs \"" + value + "\"");
        }
    }

    private String stringOf(Map<String, Object> config, String key) {
        Object value = config != null ? config.get(key) : null;
        return value != null ? value.toString() : null;
    }
}

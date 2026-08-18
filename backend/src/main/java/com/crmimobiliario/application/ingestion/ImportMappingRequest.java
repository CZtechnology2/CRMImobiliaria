package com.crmimobiliario.application.ingestion;

import com.crmimobiliario.domain.lead.LeadSource;

import java.util.Map;

/**
 * {@code mapping} associa o nome interno do campo do lead (name/email/phone/
 * interest/city/state) à coluna correspondente do arquivo, escolhida pelo
 * usuário na tela de importação a partir do preview de colunas.
 */
public record ImportMappingRequest(Map<String, String> mapping, LeadSource defaultSource) {
}

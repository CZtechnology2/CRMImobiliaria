package com.crmimobiliario.domain.lead;

/**
 * Status simples do lead. A Fase 3 (Pipeline Kanban) introduz etapas
 * configuráveis por tenant; este campo continua existindo como um resumo
 * de alto nível (ex.: para filtros rápidos e relatórios).
 */
public enum LeadStatus {
    NEW,
    CONTACTED,
    IN_PROGRESS,
    WON,
    LOST,
    MERGED
}

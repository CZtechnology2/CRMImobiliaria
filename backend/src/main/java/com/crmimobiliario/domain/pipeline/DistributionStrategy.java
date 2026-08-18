package com.crmimobiliario.domain.pipeline;

/**
 * Estratégia de escolha do corretor entre os candidatos restantes após os
 * filtros da regra (cidade, disponibilidade, origem, tipo de imóvel) serem
 * aplicados. Ver {@link com.crmimobiliario.application.pipeline.LeadDistributionEngine}.
 */
public enum DistributionStrategy {
    ROUND_ROBIN,
    LEAST_LEADS,
    HIGHEST_CONVERSION,
    FAVORITE_AGENT
}

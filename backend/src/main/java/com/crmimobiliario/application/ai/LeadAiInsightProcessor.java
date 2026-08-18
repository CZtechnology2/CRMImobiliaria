package com.crmimobiliario.application.ai;

import com.crmimobiliario.application.dashboard.AgentPerformance;
import com.crmimobiliario.application.dashboard.DashboardService;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadActivity;
import com.crmimobiliario.domain.lead.LeadActivityType;
import com.crmimobiliario.domain.lead.LeadAiPropertySuggestion;
import com.crmimobiliario.domain.property.Property;
import com.crmimobiliario.domain.user.Role;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.domain.user.UserStatus;
import com.crmimobiliario.application.property.PropertyService;
import com.crmimobiliario.infrastructure.persistence.LeadActivityJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadAiPropertySuggestionJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.integrations.ai.AiClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Worker da fila {@code lead.ai-insight} (Fase 9): pede à IA, numa única
 * chamada, score + chance de venda + sugestão de corretor + sugestão de
 * imóveis para um lead recém-criado. Separado do Listener pelo mesmo motivo
 * de sempre neste projeto: proxy {@code @Transactional} só funciona via bean
 * injetado, nunca via {@code this} dentro do {@code @RabbitListener}.
 *
 * As listas de corretores e imóveis candidatos são montadas
 * deterministicamente ANTES de chamar a IA — ela só ranqueia/justifica a
 * partir dessas listas; todo id sugerido é validado contra o conjunto de
 * candidatos antes de ser persistido, para não arriscar salvar uma
 * alucinação do modelo como se fosse um corretor ou imóvel real.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LeadAiInsightProcessor {

    private static final int MAX_PROPERTY_CANDIDATES = 20;
    private static final int MAX_PROPERTY_SUGGESTIONS = 5;

    private static final String SYSTEM_PROMPT = """
            Você é um assistente de IA para um CRM imobiliário. Sua tarefa é \
            analisar um lead recém-criado e responder ESTRITAMENTE em JSON \
            válido, sem nenhum texto fora do JSON. Nunca sugira um id de \
            corretor ou de imóvel que não esteja nas listas fornecidas no \
            prompt do usuário.""";

    private final LeadJpaRepository leadJpaRepository;
    private final PropertyService propertyService;
    private final UserJpaRepository userJpaRepository;
    private final DashboardService dashboardService;
    private final LeadAiPropertySuggestionJpaRepository propertySuggestionJpaRepository;
    private final LeadActivityJpaRepository leadActivityJpaRepository;
    private final AiClient aiClient;

    @Transactional
    public void analyze(LeadAiInsightMessage message) {
        Lead lead = leadJpaRepository.findById(message.leadId()).orElse(null);
        if (lead == null) {
            return;
        }

        List<User> candidateAgents = userJpaRepository.findAllByTenantIdAndRoleAndStatus(
                lead.getTenantId(), Role.AGENT, UserStatus.ACTIVE);
        Map<UUID, AgentPerformance> performanceByAgent = dashboardService
                .buildAgentPerformance(lead.getTenantId(), Instant.now().minus(Duration.ofDays(30))).stream()
                .collect(Collectors.toMap(AgentPerformance::userId, p -> p));
        List<Property> candidateProperties = propertyService.findAiCandidates(lead.getTenantId(), lead.getCity(),
                lead.getPropertyTypeInterest(), lead.getPriceRangeMin(), lead.getPriceRangeMax(), null, MAX_PROPERTY_CANDIDATES);

        String prompt = buildPrompt(lead, candidateAgents, performanceByAgent, candidateProperties);
        JsonNode result;
        try {
            result = aiClient.completeJson(SYSTEM_PROMPT, prompt);
        } catch (RuntimeException ex) {
            log.error("Falha ao obter análise de IA para o lead {}", lead.getId(), ex);
            return;
        }
        if (result == null) {
            return;
        }

        applyResult(lead, result, candidateAgents, candidateProperties);
    }

    private String buildPrompt(Lead lead, List<User> candidateAgents, Map<UUID, AgentPerformance> performanceByAgent,
                                List<Property> candidateProperties) {
        StringBuilder sb = new StringBuilder();
        sb.append("Dados do lead:\n");
        sb.append("- Nome: ").append(lead.getName()).append('\n');
        sb.append("- Origem: ").append(lead.getSource()).append('\n');
        if (lead.getChannel() != null) sb.append("- Canal: ").append(lead.getChannel()).append('\n');
        if (lead.getCity() != null) {
            sb.append("- Cidade/Estado: ").append(lead.getCity()).append('/').append(lead.getState() != null ? lead.getState() : "?").append('\n');
        }
        if (lead.getInterest() != null) sb.append("- Interesse relatado: ").append(lead.getInterest()).append('\n');
        if (lead.getPropertyTypeInterest() != null) sb.append("- Tipo de imóvel desejado: ").append(lead.getPropertyTypeInterest()).append('\n');
        if (lead.getBedroomsInterest() != null) sb.append("- Quartos desejados: ").append(lead.getBedroomsInterest()).append('\n');
        if (lead.getPriceRangeMin() != null || lead.getPriceRangeMax() != null) {
            sb.append("- Faixa de preço: ").append(lead.getPriceRangeMin()).append(" a ").append(lead.getPriceRangeMax()).append('\n');
        }
        sb.append("- Telefone informado: ").append(lead.getPhone() != null ? "sim" : "não").append('\n');
        sb.append("- E-mail informado: ").append(lead.getEmail() != null ? "sim" : "não").append('\n');

        sb.append("\nCorretores disponíveis (escolha o melhor pelo campo id):\n");
        if (candidateAgents.isEmpty()) {
            sb.append("(nenhum corretor ativo disponível)\n");
        }
        for (User agent : candidateAgents) {
            AgentPerformance perf = performanceByAgent.get(agent.getId());
            sb.append("- id=").append(agent.getId())
                    .append(", nome=").append(agent.getName())
                    .append(", leadsAtribuidos30d=").append(perf != null ? perf.assigned() : 0)
                    .append(", leadsGanhos30d=").append(perf != null ? perf.won() : 0)
                    .append(", taxaConversao=").append(perf != null && perf.conversionRatePercent() != null ? perf.conversionRatePercent() : "n/d")
                    .append(", tempoMedioRespostaMin=").append(perf != null && perf.avgResponseMinutes() != null ? perf.avgResponseMinutes() : "n/d")
                    .append('\n');
        }

        sb.append("\nImóveis disponíveis compatíveis (escolha até 5 pelo campo id, mais aderente primeiro):\n");
        if (candidateProperties.isEmpty()) {
            sb.append("(nenhum imóvel disponível compatível encontrado)\n");
        }
        for (Property property : candidateProperties) {
            sb.append("- id=").append(property.getId())
                    .append(", titulo=").append(property.getTitle())
                    .append(", tipo=").append(property.getType())
                    .append(", cidade=").append(property.getAddressCity())
                    .append(", preco=").append(property.getPrice())
                    .append(", quartos=").append(property.getBedrooms())
                    .append('\n');
        }

        sb.append("""

                Responda em JSON com exatamente estes campos:
                {
                  "score": <inteiro 0 a 100, qualidade/qualificação do lead>,
                  "sellChancePercent": <inteiro 0 a 100, chance estimada de fechar venda>,
                  "scoreReasoning": "<explicação curta em português>",
                  "suggestedAgentId": "<um dos ids da lista de corretores, ou null se nenhum for adequado>",
                  "agentReasoning": "<explicação curta em português, ou null>",
                  "suggestedPropertyIds": ["<id1>", "<id2>"],
                  "propertyReasoning": "<explicação curta em português, ou null>"
                }
                """);
        return sb.toString();
    }

    private void applyResult(Lead lead, JsonNode result, List<User> candidateAgents, List<Property> candidateProperties) {
        Set<UUID> validAgentIds = candidateAgents.stream().map(User::getId).collect(Collectors.toSet());
        Set<UUID> validPropertyIds = candidateProperties.stream().map(Property::getId).collect(Collectors.toSet());

        Integer score = intOrNull(result, "score");
        Integer sellChance = intOrNull(result, "sellChancePercent");
        String scoreReasoning = textOrNull(result, "scoreReasoning");
        String agentReasoning = textOrNull(result, "agentReasoning");
        String propertyReasoning = textOrNull(result, "propertyReasoning");

        UUID suggestedAgentId = uuidOrNull(textOrNull(result, "suggestedAgentId"));
        if (suggestedAgentId != null && !validAgentIds.contains(suggestedAgentId)) {
            suggestedAgentId = null;
        }

        List<UUID> suggestedPropertyIds = new ArrayList<>();
        JsonNode propertyIdsNode = result.get("suggestedPropertyIds");
        if (propertyIdsNode != null && propertyIdsNode.isArray()) {
            for (JsonNode idNode : propertyIdsNode) {
                UUID id = uuidOrNull(idNode.isNull() ? null : idNode.asString());
                if (id != null && validPropertyIds.contains(id) && !suggestedPropertyIds.contains(id)) {
                    suggestedPropertyIds.add(id);
                }
                if (suggestedPropertyIds.size() >= MAX_PROPERTY_SUGGESTIONS) {
                    break;
                }
            }
        }

        if (score != null) {
            lead.setScore(clamp(score));
        }
        lead.setAiSellChancePercent(sellChance != null ? clamp(sellChance) : null);
        lead.setAiScoreReasoning(scoreReasoning);
        lead.setAiSuggestedAgentUserId(suggestedAgentId);
        lead.setAiSuggestedAgentReasoning(suggestedAgentId != null ? agentReasoning : null);
        lead.setAiAnalyzedAt(Instant.now());
        leadJpaRepository.save(lead);

        propertySuggestionJpaRepository.deleteAllByLeadId(lead.getId());
        int position = 0;
        for (UUID propertyId : suggestedPropertyIds) {
            LeadAiPropertySuggestion suggestion = new LeadAiPropertySuggestion();
            suggestion.setTenantId(lead.getTenantId());
            suggestion.setLeadId(lead.getId());
            suggestion.setPropertyId(propertyId);
            suggestion.setPosition(position++);
            suggestion.setReasoning(propertyReasoning);
            propertySuggestionJpaRepository.save(suggestion);
        }

        LeadActivity activity = new LeadActivity();
        activity.setTenantId(lead.getTenantId());
        activity.setLeadId(lead.getId());
        activity.setType(LeadActivityType.AI_ANALYZED);
        activity.setDescription(buildActivityDescription(score, sellChance));
        leadActivityJpaRepository.save(activity);
    }

    private String buildActivityDescription(Integer score, Integer sellChance) {
        StringBuilder sb = new StringBuilder("IA analisou o lead");
        if (score != null) sb.append(": score ").append(score);
        if (sellChance != null) sb.append(", chance de venda ").append(sellChance).append('%');
        return sb.toString();
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }

    private Integer intOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && !value.isNull() && value.isNumber() ? value.asInt() : null;
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && !value.isNull() ? value.asString() : null;
    }

    private UUID uuidOrNull(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}

package com.crmimobiliario.application.ai;

import com.crmimobiliario.application.conversation.ConversationOutboundSender;
import com.crmimobiliario.application.notification.NotificationService;
import com.crmimobiliario.application.pipeline.LeadDistributionEngine;
import com.crmimobiliario.application.property.PropertyService;
import com.crmimobiliario.domain.client.Client;
import com.crmimobiliario.domain.client.ClientAiMemory;
import com.crmimobiliario.domain.conversation.Channel;
import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.domain.conversation.Conversation;
import com.crmimobiliario.domain.conversation.ConversationMessage;
import com.crmimobiliario.domain.conversation.MessageDirection;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadActivity;
import com.crmimobiliario.domain.lead.LeadActivityType;
import com.crmimobiliario.domain.lead.LeadChannel;
import com.crmimobiliario.domain.lead.LeadSource;
import com.crmimobiliario.domain.notification.NotificationType;
import com.crmimobiliario.domain.property.Property;
import com.crmimobiliario.domain.property.PropertyType;
import com.crmimobiliario.infrastructure.persistence.ChannelInstanceJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ClientAiMemoryJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ClientJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ClientMemoryEmbeddingDao;
import com.crmimobiliario.infrastructure.persistence.ConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ConversationMessageJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadActivityJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.PipelineStageJpaRepository;
import com.crmimobiliario.integrations.ai.AiClient;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Worker da fila {@code conversation-agent.turn} — núcleo do agente
 * conversacional de IA do WhatsApp. Um turno = uma mensagem inbound
 * processada: resolve cliente/lead, monta contexto (memória do cliente +
 * janela de transcript + imóveis candidatos), chama a IA, valida e grava por
 * merge os campos extraídos, responde, e decide se transfere para um humano.
 * Separado do Listener pelo mesmo motivo de sempre neste projeto: proxy
 * {@code @Transactional} só funciona via bean injetado, nunca via
 * {@code this} dentro do {@code @RabbitListener}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ConversationAgentProcessor {

    private static final int MAX_PROPERTY_CANDIDATES = 20;
    private static final int MAX_CONSECUTIVE_AI_FAILURES = 3;
    private static final int MAX_INBOUND_MESSAGES_WITHOUT_HANDOFF = 20;

    private static final List<String> HANDOFF_INTENT_PHRASES = List.of("falar com", "quero um", "quero uma", "preciso de um", "preciso de uma");
    private static final List<String> HANDOFF_TRIGGER_WORDS = List.of("corretor", "atendente", "humano", "pessoa", "vendedor");

    private static final String TRANSFER_MESSAGE =
            "Claro! Vou te transferir para um de nossos corretores agora mesmo. Só um momento.";

    private static final String SYSTEM_PROMPT = """
            Você é um assistente comercial de IA de uma imobiliária, conversando por WhatsApp com um \
            lead. Converse de forma natural e humana, uma pergunta por vez, sem parecer um formulário. \
            Nunca mencione ou invente um imóvel que não esteja na lista de imóveis disponíveis \
            fornecida no prompt do usuário. Nunca prometa agendamento, desconto ou condição que você \
            não tem certeza de poder cumprir. Marque shouldHandoff=true quando já souber cidade, tipo \
            de imóvel e faixa de preço desejados, ou quando o cliente pedir para falar com um humano. \
            Responda ESTRITAMENTE em JSON válido, sem nenhum texto fora do JSON.""";

    private final ConversationJpaRepository conversationJpaRepository;
    private final ChannelInstanceJpaRepository instanceJpaRepository;
    private final ConversationMessageJpaRepository messageJpaRepository;
    private final ClientJpaRepository clientJpaRepository;
    private final ClientAiMemoryJpaRepository clientAiMemoryJpaRepository;
    private final ClientMemoryEmbeddingDao clientMemoryEmbeddingDao;
    private final LeadJpaRepository leadJpaRepository;
    private final LeadActivityJpaRepository leadActivityJpaRepository;
    private final PipelineStageJpaRepository pipelineStageJpaRepository;
    private final PropertyService propertyService;
    private final AiClient aiClient;
    private final ConversationOutboundSender outboundMessageSender;
    private final LeadDistributionEngine distributionEngine;
    private final NotificationService notificationService;
    private final LeadAiInsightPublisher leadAiInsightPublisher;
    private final ObjectMapper objectMapper;
    private final EntityManager entityManager;

    @Transactional
    public void processTurn(ConversationAgentTurnMessage turnMessage) {
        Conversation conversation = conversationJpaRepository.findById(turnMessage.conversationId()).orElse(null);
        if (conversation == null || conversation.getHandedOffAt() != null) {
            return; // um humano pode ter assumido entre a publicação e o consumo da fila
        }
        ChannelInstance instance = instanceJpaRepository.findById(conversation.getInstanceId()).orElse(null);
        if (instance == null || !instance.isAiAgentEnabled()) {
            return;
        }
        ConversationMessage inboundMessage = messageJpaRepository.findById(turnMessage.inboundMessageId()).orElse(null);
        if (inboundMessage == null) {
            return;
        }

        Client client = resolveClient(instance.getTenantId(), conversation);
        Lead lead = resolveLead(instance.getTenantId(), conversation, client);
        ClientAiMemory memory = loadOrCreateMemory(instance.getTenantId(), client.getId());

        if (containsHandoffKeyword(inboundMessage.getContent())) {
            outboundMessageSender.send(instance, conversation, TRANSFER_MESSAGE, null, true);
            performHandoff(lead, conversation, "Cliente pediu para falar com um atendente");
            return;
        }

        List<ConversationMessage> transcript = loadTranscriptWindow(conversation.getId());
        List<Property> candidateProperties = (lead.getCity() != null && !lead.getCity().isBlank() && lead.getPropertyTypeInterest() != null)
                ? propertyService.findAiCandidates(instance.getTenantId(), lead.getCity(), lead.getPropertyTypeInterest(),
                        lead.getPriceRangeMin(), lead.getPriceRangeMax(), lead.getBedroomsInterest(), MAX_PROPERTY_CANDIDATES)
                : List.of();

        String prompt = buildPrompt(lead, memory, transcript, candidateProperties);
        JsonNode result;
        try {
            result = aiClient.completeJson(SYSTEM_PROMPT, prompt);
        } catch (RuntimeException ex) {
            log.error("Falha ao processar turno do agente de IA na conversa {}", conversation.getId(), ex);
            result = null;
        }
        if (result == null) {
            handleAiFailure(lead, conversation);
            return;
        }

        applyTurnResult(lead, memory, client, result);
        conversation.setAiFailureCount(0);

        String reply = textOrNull(result, "reply");
        if (reply != null && !reply.isBlank()) {
            outboundMessageSender.send(instance, conversation, reply, null, true);
        }
        conversationJpaRepository.save(conversation);

        boolean shouldHandoff = boolOrFalse(result, "shouldHandoff");
        long inboundCount = messageJpaRepository.countByConversationIdAndDirection(conversation.getId(), MessageDirection.INBOUND);
        if (shouldHandoff || inboundCount > MAX_INBOUND_MESSAGES_WITHOUT_HANDOFF) {
            String reason = shouldHandoff ? textOrNull(result, "handoffReason") : "Limite de mensagens sem handoff atingido";
            performHandoff(lead, conversation, reason != null ? reason : "IA decidiu transferir a conversa");
        }
    }

    private Client resolveClient(UUID tenantId, Conversation conversation) {
        if (conversation.getClientId() != null) {
            Client existing = clientJpaRepository.findById(conversation.getClientId()).orElse(null);
            if (existing != null) {
                return existing;
            }
        }
        boolean hasPhoneIdentifier = conversation.getChannel() == Channel.WHATSAPP;
        Client client = (hasPhoneIdentifier
                ? clientJpaRepository.findByTenantIdAndPhone(tenantId, conversation.getContactIdentifier())
                : Optional.<Client>empty())
                .orElseGet(() -> {
                    Client created = new Client();
                    created.setTenantId(tenantId);
                    created.setName(conversation.getContactName() != null ? conversation.getContactName() : conversation.getContactIdentifier());
                    if (hasPhoneIdentifier) {
                        created.setPhone(conversation.getContactIdentifier());
                    }
                    return clientJpaRepository.save(created);
                });
        conversation.setClientId(client.getId());
        conversationJpaRepository.save(conversation);
        return client;
    }

    private Lead resolveLead(UUID tenantId, Conversation conversation, Client client) {
        if (conversation.getLeadId() != null) {
            Lead existing = leadJpaRepository.findById(conversation.getLeadId()).orElse(null);
            if (existing != null) {
                return existing;
            }
        }

        Lead lead = new Lead();
        lead.setTenantId(tenantId);
        lead.setName(client.getName());
        if (conversation.getChannel() == Channel.WHATSAPP) {
            lead.setPhone(conversation.getContactIdentifier());
        }
        lead.setSource(leadSourceFor(conversation.getChannel()));
        lead.setChannel(leadChannelFor(conversation.getChannel()));
        lead.setClientId(client.getId());
        pipelineStageJpaRepository.findByTenantIdAndIsDefaultTrue(tenantId).ifPresent(stage -> lead.setPipelineStageId(stage.getId()));
        Lead savedLead = leadJpaRepository.save(lead);

        conversation.setLeadId(savedLead.getId());
        conversationJpaRepository.save(conversation);

        logActivity(savedLead, LeadActivityType.WHATSAPP_CONVERSATION_STARTED,
                "Conversa iniciada com o agente de IA (" + conversation.getContactIdentifier() + ")");
        return savedLead;
    }

    private LeadSource leadSourceFor(Channel channel) {
        return switch (channel) {
            case WHATSAPP -> LeadSource.WHATSAPP;
            case INSTAGRAM -> LeadSource.INSTAGRAM;
            case MESSENGER -> LeadSource.FACEBOOK_MESSENGER;
        };
    }

    private LeadChannel leadChannelFor(Channel channel) {
        return switch (channel) {
            case WHATSAPP -> LeadChannel.WHATSAPP;
            case INSTAGRAM -> LeadChannel.INSTAGRAM;
            case MESSENGER -> LeadChannel.MESSENGER;
        };
    }

    private ClientAiMemory loadOrCreateMemory(UUID tenantId, UUID clientId) {
        return clientAiMemoryJpaRepository.findByTenantIdAndClientId(tenantId, clientId).orElseGet(() -> {
            ClientAiMemory memory = new ClientAiMemory();
            memory.setTenantId(tenantId);
            memory.setClientId(clientId);
            return clientAiMemoryJpaRepository.save(memory);
        });
    }

    private List<ConversationMessage> loadTranscriptWindow(UUID conversationId) {
        List<ConversationMessage> recent = new ArrayList<>(messageJpaRepository.findTop20ByConversationIdOrderByCreatedAtDesc(conversationId));
        Collections.reverse(recent);
        return recent;
    }

    /**
     * Casa frase de intenção + palavra-gatilho em vez de frases fixas inteiras
     * ("falar com atendente") — texto real de cliente varia ("falar com UM
     * atendente", "falar com uma pessoa") e uma frase rígida perde esses
     * casos, empurrando a mensagem pro caminho da IA sem necessidade.
     */
    private boolean containsHandoffKeyword(String text) {
        if (text == null) {
            return false;
        }
        String normalized = text.toLowerCase();
        boolean hasIntent = HANDOFF_INTENT_PHRASES.stream().anyMatch(normalized::contains);
        boolean hasTrigger = HANDOFF_TRIGGER_WORDS.stream().anyMatch(normalized::contains);
        return hasIntent && hasTrigger;
    }

    private void handleAiFailure(Lead lead, Conversation conversation) {
        log.warn("Turno do agente de IA sem resultado utilizável na conversa {} (falha {}/{})",
                conversation.getId(), conversation.getAiFailureCount() + 1, MAX_CONSECUTIVE_AI_FAILURES);
        conversation.setAiFailureCount(conversation.getAiFailureCount() + 1);
        conversationJpaRepository.save(conversation);
        if (conversation.getAiFailureCount() >= MAX_CONSECUTIVE_AI_FAILURES) {
            performHandoff(lead, conversation, "Falhas repetidas da IA");
        }
    }

    private String buildPrompt(Lead lead, ClientAiMemory memory, List<ConversationMessage> transcript, List<Property> candidateProperties) {
        StringBuilder sb = new StringBuilder();
        sb.append("Dados já conhecidos do lead:\n");
        sb.append("- Nome: ").append(lead.getName()).append('\n');
        if (lead.getCity() != null) sb.append("- Cidade: ").append(lead.getCity()).append('\n');
        if (lead.getState() != null) sb.append("- Estado: ").append(lead.getState()).append('\n');
        if (lead.getPropertyTypeInterest() != null) sb.append("- Tipo de imóvel desejado: ").append(lead.getPropertyTypeInterest()).append('\n');
        if (lead.getBedroomsInterest() != null) sb.append("- Quartos desejados: ").append(lead.getBedroomsInterest()).append('\n');
        if (lead.getPriceRangeMin() != null || lead.getPriceRangeMax() != null) {
            sb.append("- Faixa de preço: ").append(lead.getPriceRangeMin()).append(" a ").append(lead.getPriceRangeMax()).append('\n');
        }
        if (lead.getInterest() != null) sb.append("- Interesse relatado: ").append(lead.getInterest()).append('\n');

        if (memory.getSummary() != null && !memory.getSummary().isBlank()) {
            sb.append("\nMemória deste cliente de conversas anteriores:\n").append(memory.getSummary()).append('\n');
        }

        sb.append("\nHistórico recente da conversa:\n");
        for (ConversationMessage m : transcript) {
            String who = m.getDirection() == MessageDirection.INBOUND ? "Cliente" : "Atendimento";
            sb.append(who).append(": ").append(m.getContent()).append('\n');
        }

        sb.append("\nImóveis disponíveis compatíveis (mencione só estes, nunca invente; use o campo id se sugerir algum):\n");
        if (candidateProperties.isEmpty()) {
            sb.append("(nenhum imóvel disponível compatível encontrado ainda — só pesquise depois de saber cidade e tipo de imóvel)\n");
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
                  "reply": "<texto em português, tom natural, uma pergunta por vez>",
                  "extractedFields": {
                    "city": "<cidade ou null>",
                    "state": "<sigla do estado ou null>",
                    "propertyTypeInterest": "<APARTMENT|HOUSE|LAND|COMMERCIAL|FARM|OTHER ou null>",
                    "bedroomsInterest": "<inteiro ou null>",
                    "priceRangeMin": "<número ou null>",
                    "priceRangeMax": "<número ou null>",
                    "interestSummary": "<frase curta do que o cliente quer, ou null>"
                  },
                  "updatedMemorySummary": "<resumo de 2 a 4 frases sobre este cliente, ou null se nada novo>",
                  "leadQualityScore": <inteiro 0 a 100>,
                  "shouldHandoff": <true ou false>,
                  "handoffReason": "<motivo curto em português, ou null>"
                }
                """);
        return sb.toString();
    }

    private void applyTurnResult(Lead lead, ClientAiMemory memory, Client client, JsonNode result) {
        JsonNode extracted = result.get("extractedFields");
        if (extracted != null && !extracted.isNull()) {
            String city = textOrNull(extracted, "city");
            if (city != null && !city.isBlank()) lead.setCity(city);

            String state = textOrNull(extracted, "state");
            if (state != null && !state.isBlank()) lead.setState(state.length() > 2 ? state.substring(0, 2).toUpperCase() : state.toUpperCase());

            PropertyType type = enumOrNull(PropertyType.class, textOrNull(extracted, "propertyTypeInterest"));
            if (type != null) lead.setPropertyTypeInterest(type);

            Integer bedrooms = intOrNull(extracted, "bedroomsInterest");
            if (bedrooms != null) lead.setBedroomsInterest(Math.max(0, Math.min(20, bedrooms)));

            BigDecimal priceMin = decimalOrNull(extracted, "priceRangeMin");
            if (priceMin != null) lead.setPriceRangeMin(priceMin);

            BigDecimal priceMax = decimalOrNull(extracted, "priceRangeMax");
            if (priceMax != null) lead.setPriceRangeMax(priceMax);

            String interestSummary = textOrNull(extracted, "interestSummary");
            if (interestSummary != null && !interestSummary.isBlank()) lead.setInterest(interestSummary);

            mergeStructuredPreferences(memory, extracted);
        }

        Integer score = intOrNull(result, "leadQualityScore");
        if (score != null) lead.setScore(Math.max(0, Math.min(100, score)));
        lead.setUpdatedAt(Instant.now());
        leadJpaRepository.save(lead);

        String updatedSummary = textOrNull(result, "updatedMemorySummary");
        boolean summaryChanged = updatedSummary != null && !updatedSummary.isBlank() && !updatedSummary.equals(memory.getSummary());
        if (summaryChanged) {
            memory.setSummary(updatedSummary);
        }
        memory.setLastInteractionAt(Instant.now());
        memory.setUpdatedAt(Instant.now());
        clientAiMemoryJpaRepository.save(memory);

        if (summaryChanged) {
            try {
                float[] embedding = aiClient.embed(updatedSummary);
                // O client/lead/memory acima ainda não foram de fato gravados no
                // Postgres — o Hibernate só faz o INSERT no flush/commit. O DAO de
                // embedding usa JDBC puro, fora da sessão do Hibernate, então sem
                // este flush explícito o INSERT bateria numa FK apontando para uma
                // linha que ainda só existe em memória (erro real reproduzido:
                // client_memory_embeddings_client_id_fkey), o que aborta a
                // transação inteira do Postgres e desfaz até a criação do lead.
                entityManager.flush();
                clientMemoryEmbeddingDao.insert(lead.getTenantId(), client.getId(), updatedSummary, embedding);
            } catch (RuntimeException ex) {
                log.warn("Falha ao gerar/gravar embedding de memória do cliente {}", client.getId(), ex);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void mergeStructuredPreferences(ClientAiMemory memory, JsonNode extracted) {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (memory.getStructuredPreferences() != null && !memory.getStructuredPreferences().isBlank()) {
            try {
                merged.putAll(objectMapper.readValue(memory.getStructuredPreferences(), Map.class));
            } catch (RuntimeException ex) {
                log.warn("Preferências estruturadas ilegíveis para o cliente {}, recomeçando do zero", memory.getClientId());
            }
        }
        for (String field : List.of("city", "state", "propertyTypeInterest", "bedroomsInterest", "priceRangeMin", "priceRangeMax", "interestSummary")) {
            JsonNode value = extracted.get(field);
            if (value != null && !value.isNull()) {
                merged.put(field, value.isNumber() ? value.asDouble() : value.asString());
            }
        }
        memory.setStructuredPreferences(objectMapper.writeValueAsString(merged));
    }

    private void performHandoff(Lead lead, Conversation conversation, String reason) {
        conversation.setHandedOffAt(Instant.now());
        conversationJpaRepository.save(conversation);

        if (lead.getResponsibleUserId() == null) {
            distributionEngine.selectAgent(lead, lead.getTenantId()).ifPresentOrElse(decision -> {
                lead.setResponsibleUserId(decision.userId());
                lead.setDistributedAt(Instant.now());
                lead.setDistributionRuleId(decision.ruleId());
                leadJpaRepository.save(lead);
                logActivity(lead, LeadActivityType.AUTO_ASSIGNED, "Lead distribuído automaticamente após handoff do agente de IA");
                notificationService.create(lead.getTenantId(), decision.userId(), NotificationType.NEW_LEAD_ASSIGNED,
                        "Novo lead qualificado pela IA",
                        "\"" + lead.getName() + "\" foi qualificado pelo agente de IA e está sob sua responsabilidade agora",
                        lead.getId(), null);
            }, () -> log.warn("Nenhum corretor elegível para o handoff do lead {} (conversa {})", lead.getId(), conversation.getId()));
        }

        logActivity(lead, LeadActivityType.AI_HANDOFF, reason != null ? reason : "Agente de IA transferiu a conversa para um humano");
        leadAiInsightPublisher.publish(new LeadAiInsightMessage(lead.getTenantId(), lead.getId()));
    }

    private void logActivity(Lead lead, LeadActivityType type, String description) {
        LeadActivity activity = new LeadActivity();
        activity.setTenantId(lead.getTenantId());
        activity.setLeadId(lead.getId());
        activity.setType(type);
        activity.setDescription(description);
        leadActivityJpaRepository.save(activity);
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && !value.isNull() ? value.asString() : null;
    }

    private Integer intOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && !value.isNull() && value.isNumber() ? value.asInt() : null;
    }

    private BigDecimal decimalOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && !value.isNull() && value.isNumber() ? BigDecimal.valueOf(value.asDouble()) : null;
    }

    private boolean boolOrFalse(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && !value.isNull() && value.asBoolean(false);
    }

    private <T extends Enum<T>> T enumOrNull(Class<T> type, String value) {
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}

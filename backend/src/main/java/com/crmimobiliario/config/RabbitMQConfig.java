package com.crmimobiliario.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fila de ingestão de leads (webhooks + importação CSV/Excel). Um único
 * consumidor processa todas as origens porque, uma vez normalizado o
 * payload em {@code LeadIngestionMessage}, a lógica de deduplicação e
 * criação do lead é a mesma independente de onde ele veio.
 */
@Configuration
public class RabbitMQConfig {

    public static final String LEAD_INGESTION_EXCHANGE = "lead.ingestion.exchange";
    public static final String LEAD_INGESTION_QUEUE = "lead.ingestion.queue";
    public static final String LEAD_INGESTION_ROUTING_KEY = "lead.ingest";

    public static final String WHATSAPP_BULK_SEND_EXCHANGE = "whatsapp.bulk-send.exchange";
    public static final String WHATSAPP_BULK_SEND_QUEUE = "whatsapp.bulk-send.queue";
    public static final String WHATSAPP_BULK_SEND_ROUTING_KEY = "whatsapp.bulk-send";

    @Bean
    public DirectExchange leadIngestionExchange() {
        return new DirectExchange(LEAD_INGESTION_EXCHANGE, true, false);
    }

    @Bean
    public Queue leadIngestionQueue() {
        return new Queue(LEAD_INGESTION_QUEUE, true);
    }

    @Bean
    public Binding leadIngestionBinding(Queue leadIngestionQueue, DirectExchange leadIngestionExchange) {
        return BindingBuilder.bind(leadIngestionQueue).to(leadIngestionExchange).with(LEAD_INGESTION_ROUTING_KEY);
    }

    /**
     * Fila do disparo em massa de WhatsApp. Um único consumidor processa uma
     * campanha por vez, com atraso entre cada envio (ver
     * WhatsAppBulkSendListener) — é o único mecanismo anti-ban real, já que o
     * WPPConnect não aplica nenhum limite de taxa no lado do servidor.
     */
    @Bean
    public DirectExchange whatsAppBulkSendExchange() {
        return new DirectExchange(WHATSAPP_BULK_SEND_EXCHANGE, true, false);
    }

    @Bean
    public Queue whatsAppBulkSendQueue() {
        return new Queue(WHATSAPP_BULK_SEND_QUEUE, true);
    }

    @Bean
    public Binding whatsAppBulkSendBinding(Queue whatsAppBulkSendQueue, DirectExchange whatsAppBulkSendExchange) {
        return BindingBuilder.bind(whatsAppBulkSendQueue).to(whatsAppBulkSendExchange).with(WHATSAPP_BULK_SEND_ROUTING_KEY);
    }

    public static final String EMAIL_NOTIFICATION_EXCHANGE = "email.notification.exchange";
    public static final String EMAIL_NOTIFICATION_QUEUE = "email.notification.queue";
    public static final String EMAIL_NOTIFICATION_ROUTING_KEY = "email.notify";

    /**
     * Fila do canal de e-mail das notificações (Fase 8). Só uma seleção de
     * NotificationType passa por aqui (ver NotificationService) — os demais
     * ficam só no alerta em-app/push, para não virar spam.
     */
    @Bean
    public DirectExchange emailNotificationExchange() {
        return new DirectExchange(EMAIL_NOTIFICATION_EXCHANGE, true, false);
    }

    @Bean
    public Queue emailNotificationQueue() {
        return new Queue(EMAIL_NOTIFICATION_QUEUE, true);
    }

    @Bean
    public Binding emailNotificationBinding(Queue emailNotificationQueue, DirectExchange emailNotificationExchange) {
        return BindingBuilder.bind(emailNotificationQueue).to(emailNotificationExchange).with(EMAIL_NOTIFICATION_ROUTING_KEY);
    }

    public static final String LEAD_AI_INSIGHT_EXCHANGE = "lead.ai-insight.exchange";
    public static final String LEAD_AI_INSIGHT_QUEUE = "lead.ai-insight.queue";
    public static final String LEAD_AI_INSIGHT_ROUTING_KEY = "lead.ai-insight";

    /**
     * Fila de análise de IA de um lead recém-criado (Fase 9): score, chance de
     * venda, sugestão de corretor e de imóveis compatíveis. Assíncrona porque
     * chama uma API externa (OpenAI) — não pode bloquear o request que criou
     * o lead nem falhar a criação se a IA estiver fora do ar.
     */
    @Bean
    public DirectExchange leadAiInsightExchange() {
        return new DirectExchange(LEAD_AI_INSIGHT_EXCHANGE, true, false);
    }

    @Bean
    public Queue leadAiInsightQueue() {
        return new Queue(LEAD_AI_INSIGHT_QUEUE, true);
    }

    @Bean
    public Binding leadAiInsightBinding(Queue leadAiInsightQueue, DirectExchange leadAiInsightExchange) {
        return BindingBuilder.bind(leadAiInsightQueue).to(leadAiInsightExchange).with(LEAD_AI_INSIGHT_ROUTING_KEY);
    }

    public static final String MESSAGE_AI_ANALYSIS_EXCHANGE = "message.ai-analysis.exchange";
    public static final String MESSAGE_AI_ANALYSIS_QUEUE = "message.ai-analysis.queue";
    public static final String MESSAGE_AI_ANALYSIS_ROUTING_KEY = "message.ai-analysis";

    /**
     * Fila de análise de sentimento/urgência de mensagens de WhatsApp
     * recebidas (Fase 9). Mesmo motivo assíncrono da fila acima.
     */
    @Bean
    public DirectExchange messageAiAnalysisExchange() {
        return new DirectExchange(MESSAGE_AI_ANALYSIS_EXCHANGE, true, false);
    }

    @Bean
    public Queue messageAiAnalysisQueue() {
        return new Queue(MESSAGE_AI_ANALYSIS_QUEUE, true);
    }

    @Bean
    public Binding messageAiAnalysisBinding(Queue messageAiAnalysisQueue, DirectExchange messageAiAnalysisExchange) {
        return BindingBuilder.bind(messageAiAnalysisQueue).to(messageAiAnalysisExchange).with(MESSAGE_AI_ANALYSIS_ROUTING_KEY);
    }

    public static final String CONVERSATION_AGENT_TURN_EXCHANGE = "conversation-agent.turn.exchange";
    public static final String CONVERSATION_AGENT_TURN_QUEUE = "conversation-agent.turn.queue";
    public static final String CONVERSATION_AGENT_TURN_ROUTING_KEY = "conversation-agent.turn";

    /**
     * Fila própria do agente conversacional de IA (núcleo): um turno por
     * mensagem inbound, quando a instância tem IA ligada e a conversa não foi
     * assumida por um humano. Fila separada de message.ai-analysis porque são
     * domínios de falha diferentes — turno conversacional (pode gerar
     * resposta, atualizar lead/memória, disparar handoff) vs. tag de
     * sentimento (só classificação).
     */
    @Bean
    public DirectExchange conversationAgentTurnExchange() {
        return new DirectExchange(CONVERSATION_AGENT_TURN_EXCHANGE, true, false);
    }

    @Bean
    public Queue conversationAgentTurnQueue() {
        return new Queue(CONVERSATION_AGENT_TURN_QUEUE, true);
    }

    @Bean
    public Binding conversationAgentTurnBinding(Queue conversationAgentTurnQueue, DirectExchange conversationAgentTurnExchange) {
        return BindingBuilder.bind(conversationAgentTurnQueue).to(conversationAgentTurnExchange).with(CONVERSATION_AGENT_TURN_ROUTING_KEY);
    }

    public static final String AUTOMATION_TRIGGER_EXCHANGE = "automation.trigger.exchange";
    public static final String AUTOMATION_TRIGGER_QUEUE = "automation.trigger.queue";
    public static final String AUTOMATION_TRIGGER_ROUTING_KEY = "automation.trigger";

    /**
     * Fila do motor de automações visuais (Fase 10): um gatilho (lead criado,
     * mensagem recebida, etc.) por mensagem. O processor busca os fluxos
     * ativos do tenant para aquele gatilho e percorre cada um — assíncrona
     * pelo mesmo motivo das demais filas de reação a evento (não pode
     * bloquear o request que originou o evento).
     */
    @Bean
    public DirectExchange automationTriggerExchange() {
        return new DirectExchange(AUTOMATION_TRIGGER_EXCHANGE, true, false);
    }

    @Bean
    public Queue automationTriggerQueue() {
        return new Queue(AUTOMATION_TRIGGER_QUEUE, true);
    }

    @Bean
    public Binding automationTriggerBinding(Queue automationTriggerQueue, DirectExchange automationTriggerExchange) {
        return BindingBuilder.bind(automationTriggerQueue).to(automationTriggerExchange).with(AUTOMATION_TRIGGER_ROUTING_KEY);
    }
}

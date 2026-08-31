package com.crmimobiliario.config;

import com.crmimobiliario.security.RequestIdFilter;
import com.crmimobiliario.security.RequestContext;
import org.aopalliance.intercept.MethodInterceptor;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.boot.amqp.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.boot.amqp.autoconfigure.RabbitTemplateCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

/**
 * Propaga o {@code X-Request-Id} através do RabbitMQ para que uma linha de
 * {@code audit_log} criada num consumidor (ex.: ingestão de lead via webhook)
 * carregue o mesmo id da requisição HTTP que originou o evento.
 *
 * - Publicação: um post-processor no {@code RabbitTemplate} copia o request id
 *   do {@link RequestContext} para o header da mensagem.
 * - Consumo: um advice no container de listeners lê o header, popula MDC +
 *   {@link RequestContext} pela duração do handler e limpa no fim (mesmo
 *   contrato do {@code TenantContext} nos listeners).
 */
@Configuration
public class RabbitRequestIdConfig {

    private static final String HEADER = RequestIdFilter.HEADER;

    @Bean
    public RabbitTemplateCustomizer requestIdPublishCustomizer() {
        return template -> template.addBeforePublishPostProcessors(message -> {
            String requestId = RequestContext.requestId();
            if (requestId != null && message.getMessageProperties().getHeader(HEADER) == null) {
                message.getMessageProperties().setHeader(HEADER, requestId);
            }
            return message;
        });
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setAdviceChain(requestIdListenerAdvice());
        return factory;
    }

    private MethodInterceptor requestIdListenerAdvice() {
        return invocation -> {
            String requestId = requestIdFromArgs(invocation.getArguments());
            try {
                MDC.put(RequestIdFilter.MDC_KEY, requestId);
                RequestContext.set(requestId);
                return invocation.proceed();
            } finally {
                RequestContext.clear();
                MDC.remove(RequestIdFilter.MDC_KEY);
            }
        };
    }

    private static String requestIdFromArgs(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof Message message) {
                Object header = message.getMessageProperties().getHeader(HEADER);
                if (header != null) {
                    return header.toString();
                }
            }
        }
        // mensagem sem header (publicada fora de uma requisição) — id próprio,
        // prefixado para deixar claro que nasceu no consumidor.
        return "amqp-" + UUID.randomUUID();
    }
}

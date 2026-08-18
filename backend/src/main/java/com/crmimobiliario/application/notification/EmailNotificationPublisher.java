package com.crmimobiliario.application.notification;

import com.crmimobiliario.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class EmailNotificationPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public void publish(EmailNotificationMessage message) {
        String json = objectMapper.writeValueAsString(message);
        rabbitTemplate.convertAndSend(RabbitMQConfig.EMAIL_NOTIFICATION_EXCHANGE, RabbitMQConfig.EMAIL_NOTIFICATION_ROUTING_KEY, json);
    }
}

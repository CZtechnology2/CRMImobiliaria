package com.crmimobiliario.application.notification;

import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Separado do listener pelo mesmo motivo de sempre neste projeto: métodos
 * @Transactional só são interceptados pelo proxy do Spring quando chamados
 * via bean injetado, nunca via {@code this} de dentro do @RabbitListener.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailNotificationProcessor {

    private final UserJpaRepository userJpaRepository;
    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String fromAddress;

    @Transactional(readOnly = true)
    public void send(EmailNotificationMessage message) {
        User user = userJpaRepository.findByIdAndTenantId(message.userId(), message.tenantId()).orElse(null);
        if (user == null || !user.isEmailNotificationsEnabled()) {
            return;
        }

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(fromAddress);
        mail.setTo(user.getEmail());
        mail.setSubject(message.subject());
        mail.setText(message.body());
        try {
            mailSender.send(mail);
        } catch (RuntimeException ex) {
            log.error("Falha ao enviar e-mail de notificação para {}", user.getEmail(), ex);
        }
    }
}

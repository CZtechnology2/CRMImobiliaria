package com.crmimobiliario.application.notification;

import com.crmimobiliario.domain.user.Role;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailNotificationProcessorTest {

    @Mock
    private UserJpaRepository userJpaRepository;

    @Mock
    private JavaMailSender mailSender;

    private EmailNotificationProcessor processor;

    private final UUID tenantId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        processor = new EmailNotificationProcessor(userJpaRepository, mailSender);
        ReflectionTestUtils.setField(processor, "fromAddress", "naoresponda@crmimobiliario.local");
    }

    @Test
    void enviaEmailQuandoUsuarioTemCanalHabilitado() {
        User user = buildUser(true);
        when(userJpaRepository.findByIdAndTenantId(userId, tenantId)).thenReturn(Optional.of(user));

        processor.send(new EmailNotificationMessage(tenantId, userId, "Novo lead atribuído", "\"Fulano\" está com você"));

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void naoEnviaEmailQuandoUsuarioDesativouOCanal() {
        User user = buildUser(false);
        when(userJpaRepository.findByIdAndTenantId(userId, tenantId)).thenReturn(Optional.of(user));

        processor.send(new EmailNotificationMessage(tenantId, userId, "Novo lead atribuído", "\"Fulano\" está com você"));

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void naoEnviaEmailNemQuebraQuandoUsuarioNaoExisteMais() {
        when(userJpaRepository.findByIdAndTenantId(userId, tenantId)).thenReturn(Optional.empty());

        processor.send(new EmailNotificationMessage(tenantId, userId, "Novo lead atribuído", "\"Fulano\" está com você"));

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    private User buildUser(boolean emailNotificationsEnabled) {
        User user = new User();
        user.setId(userId);
        user.setTenantId(tenantId);
        user.setName("Corretor Teste");
        user.setEmail("corretor@example.com");
        user.setPasswordHash("hash");
        user.setRole(Role.AGENT);
        user.setEmailNotificationsEnabled(emailNotificationsEnabled);
        return user;
    }
}

package com.crmimobiliario.application.notification;

import com.crmimobiliario.domain.notification.Notification;
import com.crmimobiliario.domain.notification.NotificationType;
import com.crmimobiliario.infrastructure.persistence.NotificationJpaRepository;
import com.crmimobiliario.realtime.RealtimeEventPublisher;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationService {

    /** Só estes tipos justificam sair da caixa de entrada — os demais ficam no sino/push para não virar spam. */
    private static final Set<NotificationType> EMAIL_ELIGIBLE_TYPES =
            EnumSet.of(NotificationType.NEW_LEAD_ASSIGNED, NotificationType.APPOINTMENT_REMINDER);

    private final NotificationJpaRepository notificationJpaRepository;
    private final RealtimeEventPublisher realtimeEventPublisher;
    private final EmailNotificationPublisher emailNotificationPublisher;

    @Transactional(readOnly = true)
    public java.util.List<NotificationResponse> listNotifications(AuthenticatedUser actor) {
        return notificationJpaRepository.findTop50ByTenantIdAndUserIdOrderByCreatedAtDesc(actor.tenantId(), actor.userId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(AuthenticatedUser actor) {
        return notificationJpaRepository.countByTenantIdAndUserIdAndReadFalse(actor.tenantId(), actor.userId());
    }

    @Transactional
    public void markRead(UUID id, AuthenticatedUser actor) {
        Notification notification = notificationJpaRepository.findByIdAndTenantIdAndUserId(id, actor.tenantId(), actor.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Notificação não encontrada"));
        notification.setRead(true);
        notificationJpaRepository.save(notification);
    }

    @Transactional
    public void markAllRead(AuthenticatedUser actor) {
        notificationJpaRepository.markAllRead(actor.tenantId(), actor.userId());
    }

    @Transactional(readOnly = true)
    public boolean alreadyNotifiedRecently(UUID tenantId, UUID leadId, NotificationType type, Instant since) {
        return notificationJpaRepository.existsByTenantIdAndLeadIdAndTypeAndCreatedAtGreaterThanEqual(tenantId, leadId, type, since);
    }

    /** Usado pelos jobs agendados (fora de uma requisição HTTP, sem AuthenticatedUser). */
    @Transactional
    public Notification create(UUID tenantId, UUID userId, NotificationType type, String title, String message,
                                UUID leadId, UUID appointmentId) {
        Notification notification = new Notification();
        notification.setTenantId(tenantId);
        notification.setUserId(userId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setLeadId(leadId);
        notification.setAppointmentId(appointmentId);
        notification = notificationJpaRepository.save(notification);

        realtimeEventPublisher.notifyUser(userId, "/queue/notifications", toResponse(notification));
        if (EMAIL_ELIGIBLE_TYPES.contains(type)) {
            emailNotificationPublisher.publish(new EmailNotificationMessage(tenantId, userId, title, message));
        }
        return notification;
    }

    private NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(), notification.getType(), notification.getTitle(), notification.getMessage(),
                notification.getLeadId(), notification.getAppointmentId(), notification.isRead(), notification.getCreatedAt());
    }
}

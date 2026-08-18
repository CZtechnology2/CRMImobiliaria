package com.crmimobiliario.jobs;

import com.crmimobiliario.application.notification.NotificationService;
import com.crmimobiliario.domain.appointment.Appointment;
import com.crmimobiliario.domain.appointment.AppointmentStatus;
import com.crmimobiliario.domain.notification.NotificationType;
import com.crmimobiliario.domain.tenant.Tenant;
import com.crmimobiliario.infrastructure.persistence.AppointmentJpaRepository;
import com.crmimobiliario.infrastructure.persistence.TenantJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Varre compromissos agendados de todos os tenants a cada minuto e dispara
 * uma notificação em-app quando falta menos que `reminderMinutesBefore` para
 * o início. Roda fora de uma requisição HTTP, então o {@link TenantContext}
 * precisa ser definido manualmente por tenant (nunca é limpo pelo
 * JwtAuthenticationFilter aqui).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AppointmentReminderJob {

    private static final Duration LOOKAHEAD_WINDOW = Duration.ofHours(24);
    private static final DateTimeFormatter DISPLAY_FORMAT = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final TenantJpaRepository tenantJpaRepository;
    private final AppointmentJpaRepository appointmentJpaRepository;
    private final NotificationService notificationService;

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void run() {
        Instant now = Instant.now();
        Instant windowEnd = now.plus(LOOKAHEAD_WINDOW);
        for (Tenant tenant : tenantJpaRepository.findAll()) {
            try {
                TenantContext.set(tenant.getId());
                processTenant(tenant.getId(), now, windowEnd);
            } catch (RuntimeException ex) {
                log.error("Falha ao processar lembretes de agenda do tenant {}", tenant.getId(), ex);
            } finally {
                TenantContext.clear();
            }
        }
    }

    private void processTenant(java.util.UUID tenantId, Instant now, Instant windowEnd) {
        List<Appointment> candidates = appointmentJpaRepository
                .findAllByTenantIdAndStatusAndReminderSentAtIsNullAndStartAtBetween(tenantId, AppointmentStatus.SCHEDULED, now, windowEnd);

        for (Appointment appointment : candidates) {
            int minutesBefore = appointment.getReminderMinutesBefore() != null ? appointment.getReminderMinutesBefore() : 30;
            Instant fireAt = appointment.getStartAt().minus(Duration.ofMinutes(minutesBefore));
            if (fireAt.isAfter(now)) {
                continue;
            }
            notificationService.create(tenantId, appointment.getResponsibleUserId(), NotificationType.APPOINTMENT_REMINDER,
                    "Compromisso em breve",
                    appointment.getTitle() + " às " + DISPLAY_FORMAT.format(appointment.getStartAt().atZone(java.time.ZoneOffset.UTC)),
                    appointment.getLeadId(), appointment.getId());
            appointment.setReminderSentAt(now);
            appointmentJpaRepository.save(appointment);
        }
    }
}

package com.crmimobiliario.application.appointment;

import com.crmimobiliario.application.automation.AutomationTriggerMessage;
import com.crmimobiliario.application.automation.AutomationTriggerPublisher;
import com.crmimobiliario.application.client.ClientService;
import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.application.property.PropertyService;
import com.crmimobiliario.domain.automation.AutomationTriggerType;
import com.crmimobiliario.domain.appointment.Appointment;
import com.crmimobiliario.domain.appointment.AppointmentStatus;
import com.crmimobiliario.domain.client.Client;
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadActivity;
import com.crmimobiliario.domain.lead.LeadActivityType;
import com.crmimobiliario.domain.property.Property;
import com.crmimobiliario.domain.user.User;
import com.crmimobiliario.infrastructure.persistence.AppointmentJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ClientJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadActivityJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.PropertyJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentJpaRepository appointmentJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final LeadActivityJpaRepository leadActivityJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final ClientJpaRepository clientJpaRepository;
    private final PropertyJpaRepository propertyJpaRepository;
    private final ClientService clientService;
    private final PropertyService propertyService;
    private final AutomationTriggerPublisher automationTriggerPublisher;

    @Transactional(readOnly = true)
    public List<AppointmentResponse> listAppointments(AuthenticatedUser actor, Instant from, Instant to,
                                                         UUID responsibleUserId, UUID leadId, AppointmentStatus status) {
        Specification<Appointment> spec = buildFilter(actor.tenantId(), from, to, responsibleUserId, leadId, status);
        return toResponses(appointmentJpaRepository.findAll(spec));
    }

    @Transactional(readOnly = true)
    public AppointmentResponse getAppointment(UUID id, AuthenticatedUser actor) {
        return toResponse(findOwned(id, actor));
    }

    @Transactional
    public AppointmentResponse createAppointment(AppointmentRequest request, AuthenticatedUser actor) {
        UUID responsibleUserId = request.responsibleUserId() != null ? request.responsibleUserId() : actor.userId();
        userJpaRepository.findByIdAndTenantId(responsibleUserId, actor.tenantId())
                .orElseThrow(() -> new BusinessException("Responsável informado não pertence ao seu tenant"));

        Appointment appointment = new Appointment();
        appointment.setTenantId(actor.tenantId());
        appointment.setCreatedByUserId(actor.userId());
        appointment.setResponsibleUserId(responsibleUserId);
        applyRequest(appointment, request, actor);
        appointment = appointmentJpaRepository.save(appointment);

        if (appointment.getLeadId() != null) {
            logLeadActivity(appointment, LeadActivityType.APPOINTMENT_SCHEDULED,
                    "Compromisso agendado: " + appointment.getTitle(), actor);
            automationTriggerPublisher.publish(new AutomationTriggerMessage(actor.tenantId(), AutomationTriggerType.APPOINTMENT_SCHEDULED, appointment.getId()));
        }

        return toResponse(appointment);
    }

    @Transactional
    public AppointmentResponse updateAppointment(UUID id, AppointmentRequest request, AuthenticatedUser actor) {
        Appointment appointment = findOwned(id, actor);
        if (appointment.getStatus() != AppointmentStatus.SCHEDULED) {
            throw new BusinessException("Só é possível editar compromissos ainda agendados");
        }
        if (request.responsibleUserId() != null) {
            userJpaRepository.findByIdAndTenantId(request.responsibleUserId(), actor.tenantId())
                    .orElseThrow(() -> new BusinessException("Responsável informado não pertence ao seu tenant"));
            appointment.setResponsibleUserId(request.responsibleUserId());
        }

        Instant previousStart = appointment.getStartAt();
        applyRequest(appointment, request, actor);
        if (!Objects.equals(previousStart, appointment.getStartAt())) {
            appointment.setReminderSentAt(null);
        }
        appointment.setUpdatedAt(Instant.now());
        return toResponse(appointmentJpaRepository.save(appointment));
    }

    @Transactional
    public AppointmentResponse completeAppointment(UUID id, CompleteAppointmentRequest request, AuthenticatedUser actor) {
        Appointment appointment = findOwned(id, actor);
        if (appointment.getStatus() != AppointmentStatus.SCHEDULED) {
            throw new BusinessException("Compromisso já foi concluído ou cancelado");
        }
        appointment.setStatus(AppointmentStatus.COMPLETED);
        appointment.setOutcome(request.outcome());
        appointment.setUpdatedAt(Instant.now());
        appointment = appointmentJpaRepository.save(appointment);

        if (appointment.getLeadId() != null) {
            logLeadActivity(appointment, LeadActivityType.APPOINTMENT_COMPLETED,
                    "Compromisso \"" + appointment.getTitle() + "\" concluído: " + request.outcome(), actor);
        }

        return toResponse(appointment);
    }

    @Transactional
    public AppointmentResponse cancelAppointment(UUID id, AuthenticatedUser actor) {
        Appointment appointment = findOwned(id, actor);
        if (appointment.getStatus() != AppointmentStatus.SCHEDULED) {
            throw new BusinessException("Compromisso já foi concluído ou cancelado");
        }
        appointment.setStatus(AppointmentStatus.CANCELED);
        appointment.setUpdatedAt(Instant.now());
        appointment = appointmentJpaRepository.save(appointment);

        if (appointment.getLeadId() != null) {
            logLeadActivity(appointment, LeadActivityType.APPOINTMENT_CANCELED,
                    "Compromisso \"" + appointment.getTitle() + "\" cancelado", actor);
        }

        return toResponse(appointment);
    }

    @Transactional
    public void deleteAppointment(UUID id, AuthenticatedUser actor) {
        appointmentJpaRepository.delete(findOwned(id, actor));
    }

    @Transactional(readOnly = true)
    public String exportIcs(UUID id, AuthenticatedUser actor) {
        return IcsGenerator.generate(List.of(findOwned(id, actor)));
    }

    /** Feed .ics público por token, para assinatura no Google Calendar/Outlook — ver {@code User.calendarToken}. */
    @Transactional(readOnly = true)
    public String exportIcsForCalendarToken(String calendarToken) {
        User user = userJpaRepository.findByCalendarToken(calendarToken)
                .orElseThrow(() -> new ResourceNotFoundException("Agenda não encontrada"));
        // Rota pública (sem JWT): o tenant vem do usuário dono do token, não do
        // JwtAuthenticationFilter. Necessário para a política de RLS de
        // appointments. Limpeza por requisição: JwtAuthenticationFilter.
        TenantContext.set(user.getTenantId());
        List<Appointment> upcoming = appointmentJpaRepository
                .findAllByResponsibleUserIdAndStatusOrderByStartAtAsc(user.getId(), AppointmentStatus.SCHEDULED);
        return IcsGenerator.generate(upcoming);
    }

    private Appointment findOwned(UUID id, AuthenticatedUser actor) {
        return appointmentJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Compromisso não encontrado"));
    }

    private void applyRequest(Appointment appointment, AppointmentRequest request, AuthenticatedUser actor) {
        appointment.setType(request.type());
        appointment.setTitle(request.title());
        appointment.setDescription(request.description());
        appointment.setStartAt(request.startAt());
        appointment.setEndAt(request.endAt());
        appointment.setLocation(request.location());
        appointment.setReminderMinutesBefore(request.reminderMinutesBefore() != null ? request.reminderMinutesBefore() : 30);

        if (request.leadId() != null) {
            leadJpaRepository.findByIdAndTenantId(request.leadId(), actor.tenantId())
                    .orElseThrow(() -> new BusinessException("Lead informado não pertence ao seu tenant"));
        }
        appointment.setLeadId(request.leadId());

        if (request.clientId() != null) {
            clientService.requireOwned(request.clientId(), actor);
        }
        appointment.setClientId(request.clientId());

        if (request.propertyId() != null) {
            propertyService.requireOwned(request.propertyId(), actor);
        }
        appointment.setPropertyId(request.propertyId());
    }

    private void logLeadActivity(Appointment appointment, LeadActivityType type, String description, AuthenticatedUser actor) {
        Lead lead = leadJpaRepository.findById(appointment.getLeadId()).orElse(null);
        if (lead == null) {
            return;
        }
        LeadActivity activity = new LeadActivity();
        activity.setTenantId(lead.getTenantId());
        activity.setLeadId(lead.getId());
        activity.setType(type);
        activity.setDescription(description);
        activity.setActorUserId(actor.userId());
        leadActivityJpaRepository.save(activity);
    }

    private Specification<Appointment> buildFilter(UUID tenantId, Instant from, Instant to, UUID responsibleUserId,
                                                     UUID leadId, AppointmentStatus status) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            if (from != null) predicates.add(cb.greaterThanOrEqualTo(root.get("startAt"), from));
            if (to != null) predicates.add(cb.lessThanOrEqualTo(root.get("startAt"), to));
            if (responsibleUserId != null) predicates.add(cb.equal(root.get("responsibleUserId"), responsibleUserId));
            if (leadId != null) predicates.add(cb.equal(root.get("leadId"), leadId));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private List<AppointmentResponse> toResponses(List<Appointment> appointments) {
        Set<UUID> userIds = appointments.stream().map(Appointment::getResponsibleUserId).collect(Collectors.toSet());
        Set<UUID> leadIds = appointments.stream().map(Appointment::getLeadId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<UUID> clientIds = appointments.stream().map(Appointment::getClientId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<UUID> propertyIds = appointments.stream().map(Appointment::getPropertyId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<UUID, String> userNames = userJpaRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName));
        Map<UUID, String> leadNames = leadJpaRepository.findAllById(leadIds).stream()
                .collect(Collectors.toMap(Lead::getId, Lead::getName));
        Map<UUID, String> clientNames = clientJpaRepository.findAllById(clientIds).stream()
                .collect(Collectors.toMap(Client::getId, Client::getName));
        Map<UUID, String> propertyTitles = propertyJpaRepository.findAllById(propertyIds).stream()
                .collect(Collectors.toMap(Property::getId, Property::getTitle));

        return appointments.stream().map(a -> toResponse(a, userNames, leadNames, clientNames, propertyTitles)).toList();
    }

    private AppointmentResponse toResponse(Appointment appointment) {
        return toResponses(List.of(appointment)).get(0);
    }

    private AppointmentResponse toResponse(Appointment appointment, Map<UUID, String> userNames, Map<UUID, String> leadNames,
                                            Map<UUID, String> clientNames, Map<UUID, String> propertyTitles) {
        EntityRef responsible = new EntityRef(appointment.getResponsibleUserId(), userNames.get(appointment.getResponsibleUserId()));
        EntityRef lead = appointment.getLeadId() == null ? null : new EntityRef(appointment.getLeadId(), leadNames.get(appointment.getLeadId()));
        EntityRef client = appointment.getClientId() == null ? null : new EntityRef(appointment.getClientId(), clientNames.get(appointment.getClientId()));
        EntityRef property = appointment.getPropertyId() == null ? null : new EntityRef(appointment.getPropertyId(), propertyTitles.get(appointment.getPropertyId()));

        return new AppointmentResponse(
                appointment.getId(), appointment.getType(), appointment.getTitle(), appointment.getDescription(),
                appointment.getStartAt(), appointment.getEndAt(), appointment.getLocation(),
                lead, client, property, responsible, appointment.getStatus(), appointment.getReminderMinutesBefore(),
                appointment.getReminderSentAt(), appointment.getOutcome(), appointment.getCreatedAt(), appointment.getUpdatedAt());
    }
}

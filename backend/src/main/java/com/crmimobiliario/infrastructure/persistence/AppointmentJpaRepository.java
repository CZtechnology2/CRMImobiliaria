package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.appointment.Appointment;
import com.crmimobiliario.domain.appointment.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppointmentJpaRepository extends JpaRepository<Appointment, UUID>, JpaSpecificationExecutor<Appointment> {

    Optional<Appointment> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Appointment> findAllByTenantIdAndStatusAndReminderSentAtIsNullAndStartAtBetween(
            UUID tenantId, AppointmentStatus status, Instant from, Instant to);

    List<Appointment> findAllByResponsibleUserIdAndStatusOrderByStartAtAsc(UUID responsibleUserId, AppointmentStatus status);
}

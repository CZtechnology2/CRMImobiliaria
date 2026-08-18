package com.crmimobiliario.presentation.appointment;

import com.crmimobiliario.application.appointment.AppointmentRequest;
import com.crmimobiliario.application.appointment.AppointmentResponse;
import com.crmimobiliario.application.appointment.AppointmentService;
import com.crmimobiliario.application.appointment.CompleteAppointmentRequest;
import com.crmimobiliario.domain.appointment.AppointmentStatus;
import com.crmimobiliario.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/appointments")
@RequiredArgsConstructor
@Tag(name = "Agenda")
public class AppointmentController {

    private final AppointmentService appointmentService;

    @GetMapping
    @PreAuthorize("hasAuthority('APPOINTMENT_VIEW')")
    public List<AppointmentResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) UUID responsibleUserId,
            @RequestParam(required = false) UUID leadId,
            @RequestParam(required = false) AppointmentStatus status) {
        return appointmentService.listAppointments(actor, from, to, responsibleUserId, leadId, status);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('APPOINTMENT_VIEW')")
    public AppointmentResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return appointmentService.getAppointment(id, actor);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('APPOINTMENT_CREATE')")
    public ResponseEntity<AppointmentResponse> create(
            @Valid @RequestBody AppointmentRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(appointmentService.createAppointment(request, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('APPOINTMENT_UPDATE')")
    public AppointmentResponse update(
            @PathVariable UUID id, @Valid @RequestBody AppointmentRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return appointmentService.updateAppointment(id, request, actor);
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('APPOINTMENT_UPDATE')")
    public AppointmentResponse complete(
            @PathVariable UUID id, @Valid @RequestBody CompleteAppointmentRequest request, @AuthenticationPrincipal AuthenticatedUser actor) {
        return appointmentService.completeAppointment(id, request, actor);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('APPOINTMENT_UPDATE')")
    public AppointmentResponse cancel(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return appointmentService.cancelAppointment(id, actor);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('APPOINTMENT_DELETE')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        appointmentService.deleteAppointment(id, actor);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/{id}/ics", produces = "text/calendar")
    @PreAuthorize("hasAuthority('APPOINTMENT_VIEW')")
    public ResponseEntity<String> exportIcs(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/calendar;charset=UTF-8"))
                .body(appointmentService.exportIcs(id, actor));
    }

    /** Feed público de assinatura .ics — sem JWT, protegido pelo token de agenda do usuário (ver SecurityConfig). */
    @GetMapping(value = "/calendar/{calendarToken}.ics", produces = "text/calendar")
    public ResponseEntity<String> calendarFeed(@PathVariable String calendarToken) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/calendar;charset=UTF-8"))
                .body(appointmentService.exportIcsForCalendarToken(calendarToken));
    }
}

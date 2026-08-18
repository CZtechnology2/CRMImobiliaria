package com.crmimobiliario.application.appointment;

import com.crmimobiliario.domain.appointment.Appointment;
import com.crmimobiliario.domain.appointment.AppointmentStatus;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Gera arquivos iCalendar (RFC 5545) a partir de compromissos, para exportação avulsa ou assinatura por URL. */
public final class IcsGenerator {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private IcsGenerator() {
    }

    public static String generate(List<Appointment> appointments) {
        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCALENDAR\r\n");
        sb.append("VERSION:2.0\r\n");
        sb.append("PRODID:-//CRM Imobiliario//Agenda//PT\r\n");
        sb.append("CALSCALE:GREGORIAN\r\n");
        for (Appointment appointment : appointments) {
            appendEvent(sb, appointment);
        }
        sb.append("END:VCALENDAR\r\n");
        return sb.toString();
    }

    private static void appendEvent(StringBuilder sb, Appointment appointment) {
        Instant end = appointment.getEndAt() != null ? appointment.getEndAt() : appointment.getStartAt().plusSeconds(3600);
        sb.append("BEGIN:VEVENT\r\n");
        sb.append("UID:").append(appointment.getId()).append("@crmimobiliario\r\n");
        sb.append("DTSTAMP:").append(STAMP.format(Instant.now())).append("\r\n");
        sb.append("DTSTART:").append(STAMP.format(appointment.getStartAt())).append("\r\n");
        sb.append("DTEND:").append(STAMP.format(end)).append("\r\n");
        sb.append("SUMMARY:").append(escape(appointment.getTitle())).append("\r\n");
        if (appointment.getDescription() != null) {
            sb.append("DESCRIPTION:").append(escape(appointment.getDescription())).append("\r\n");
        }
        if (appointment.getLocation() != null) {
            sb.append("LOCATION:").append(escape(appointment.getLocation())).append("\r\n");
        }
        sb.append("STATUS:").append(appointment.getStatus() == AppointmentStatus.CANCELED ? "CANCELLED" : "CONFIRMED").append("\r\n");
        sb.append("END:VEVENT\r\n");
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\n", "\\n");
    }
}

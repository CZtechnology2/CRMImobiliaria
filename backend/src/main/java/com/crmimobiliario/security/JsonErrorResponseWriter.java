package com.crmimobiliario.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;

/**
 * Escreve o corpo de erro (formato {@link com.crmimobiliario.presentation.exception.ApiErrorResponse})
 * sem depender de um bean ObjectMapper gerenciado pelo Spring. Usado apenas
 * pelos handlers de autenticação/autorização, que rodam fora do
 * {@code @RestControllerAdvice} (antes do DispatcherServlet), e cujo payload
 * é fixo e simples o bastante para não justificar essa dependência.
 */
@Component
public class JsonErrorResponseWriter {

    public void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        String json = """
                {"timestamp":"%s","status":%d,"error":"%s","message":"%s","path":"%s","fieldErrors":[]}""".formatted(
                Instant.now(),
                status.value(),
                escape(status.getReasonPhrase()),
                escape(message),
                escape(request.getRequestURI()));

        response.getWriter().write(json);
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}

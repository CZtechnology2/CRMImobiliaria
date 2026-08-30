package com.crmimobiliario.application.conversation;

import jakarta.validation.constraints.NotBlank;

/**
 * {@code override}: só tem efeito quando o contato está descadastrado
 * (opt-out) — corretor humano pode forçar o envio 1:1 mesmo assim, mas fica
 * registrado em auditoria (ver {@code ConversationService#sendMessage}).
 * Ignorado silenciosamente quando o contato não está bloqueado.
 *
 * {@code Boolean} (não {@code boolean}) de propósito: o Jackson deste projeto
 * rejeita com {@code MismatchedInputException} um corpo JSON que omite um
 * campo primitivo (a maioria dos clientes existentes só manda
 * {@code content}); o construtor compacto normaliza o {@code null} para
 * {@code false}, preservando o comportamento de "default" do primitivo sem
 * quebrar clientes antigos.
 */
public record SendMessageRequest(@NotBlank String content, Boolean override) {
    public SendMessageRequest {
        if (override == null) {
            override = false;
        }
    }
}

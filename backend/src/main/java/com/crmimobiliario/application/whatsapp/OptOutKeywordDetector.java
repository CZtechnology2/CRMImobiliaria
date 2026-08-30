package com.crmimobiliario.application.whatsapp;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Detecta se uma mensagem inbound é um pedido de descadastro. Casamento por
 * palavra/frase inteira (não substring solta) sobre o texto normalizado
 * (minúsculo, sem acento) — evita falso positivo em frases como "vou
 * <b>parar</b> de trabalhar sábado" não caindo aqui só por conter "parar"
 * dentro de outra palavra (usa fronteira de palavra do regex), mas ainda
 * assim aceita a palavra sozinha em qualquer posição da frase, como o
 * usuário de verdade escreve ("Parar", "PARE JA", "quero parar").
 */
@Component
public class OptOutKeywordDetector {

    private static final List<String> KEYWORDS = List.of(
            "sair", "parar", "pare", "descadastrar", "remover", "nao quero mais", "stop", "cancelar");

    private static final List<Pattern> PATTERNS = KEYWORDS.stream()
            .map(keyword -> Pattern.compile("\\b" + Pattern.quote(keyword) + "\\b"))
            .toList();

    public boolean matches(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String normalized = normalize(text);
        return PATTERNS.stream().anyMatch(pattern -> pattern.matcher(normalized).find());
    }

    private String normalize(String text) {
        String withoutDiacritics = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return withoutDiacritics.toLowerCase();
    }
}

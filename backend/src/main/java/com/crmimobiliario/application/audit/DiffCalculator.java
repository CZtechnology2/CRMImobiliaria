package com.crmimobiliario.application.audit;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Reduz um par (antes, depois) ao diff dos campos que mudaram, com PII
 * tratada conforme a política:
 * <ul>
 *   <li>segredos ({@code passwordHash}, tokens, chaves) são <b>omitidos</b> —
 *       nunca entram no diff;</li>
 *   <li>PII de contato ({@code email}, {@code phone}, documento) é
 *       <b>mascarada preservando a detecção de mudança</b> ({@code ***1234}),
 *       para dar pra investigar "trocaram o telefone do lead" sem expor o
 *       dado em claro;</li>
 *   <li>ruído estrutural ({@code id}, {@code tenantId}, timestamps) é
 *       ignorado.</li>
 * </ul>
 */
@Component
public class DiffCalculator {

    private static final Set<String> OMIT = Set.of(
            "passwordhash", "password", "initialpassword", "tokenhash", "token", "refreshtoken",
            "webhooktoken", "providertoken", "calendartoken", "secretkey", "appsecret", "apikey");

    private static final Set<String> MASK = Set.of(
            "email", "phone", "phonenumber", "document", "cpf", "cnpj", "rg");

    private static final Set<String> IGNORE = Set.of(
            "id", "tenantid", "createdat", "updatedat", "version");

    private final ObjectMapper objectMapper;

    public DiffCalculator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public record DiffResult(Map<String, Object> before, Map<String, Object> after) {
    }

    /** {@code before == null} = criação; {@code after == null} = exclusão. */
    public DiffResult diff(Object before, Object after) {
        Map<String, Object> b = normalize(before);
        Map<String, Object> a = normalize(after);

        if (b == null) {
            return new DiffResult(null, a);
        }
        if (a == null) {
            return new DiffResult(b, null);
        }

        Map<String, Object> changedBefore = new LinkedHashMap<>();
        Map<String, Object> changedAfter = new LinkedHashMap<>();
        Set<String> keys = new TreeSet<>();
        keys.addAll(b.keySet());
        keys.addAll(a.keySet());
        for (String key : keys) {
            Object bv = b.get(key);
            Object av = a.get(key);
            if (!Objects.equals(bv, av)) {
                changedBefore.put(key, bv);
                changedAfter.put(key, av);
            }
        }
        if (changedBefore.isEmpty()) {
            return new DiffResult(null, null);
        }
        return new DiffResult(changedBefore, changedAfter);
    }

    private Map<String, Object> normalize(Object value) {
        if (value == null) {
            return null;
        }
        Map<String, Object> raw = objectMapper.convertValue(value, new TypeReference<LinkedHashMap<String, Object>>() {
        });
        Map<String, Object> out = new LinkedHashMap<>();
        raw.forEach((key, v) -> {
            String norm = key.toLowerCase(Locale.ROOT).replace("_", "");
            if (IGNORE.contains(norm) || OMIT.contains(norm)) {
                return;
            }
            out.put(key, MASK.contains(norm) ? maskValue(v) : v);
        });
        return out;
    }

    private static Object maskValue(Object value) {
        if (!(value instanceof String s) || s.isBlank()) {
            return value;
        }
        int at = s.indexOf('@');
        if (at > 0) {
            // e-mail: esconde o local, mantém o domínio (a1***@dominio.com)
            String local = s.substring(0, at);
            String prefix = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
            return prefix + "***" + s.substring(at);
        }
        return s.length() <= 4 ? "***" : "***" + s.substring(s.length() - 4);
    }
}

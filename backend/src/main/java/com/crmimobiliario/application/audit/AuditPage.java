package com.crmimobiliario.application.audit;

import java.util.List;

/**
 * Página de auditoria com paginação por keyset (cursor). Sem total: um
 * {@code COUNT(*)} exato sobre a trilha é o que estoura o orçamento de 1s.
 * {@code nextCursor == null} = última página.
 */
public record AuditPage(List<AuditLogResponse> items, String nextCursor) {
}

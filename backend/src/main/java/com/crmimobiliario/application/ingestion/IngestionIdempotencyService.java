package com.crmimobiliario.application.ingestion;

import com.crmimobiliario.domain.ingestion.IngestionChannel;
import com.crmimobiliario.domain.ingestion.IngestionIdempotencyRecord;
import com.crmimobiliario.infrastructure.persistence.IngestionIdempotencyJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Trava de idempotência por evento de ingestão: {@code claim} reserva
 * {@code (tenantId, channel, externalId)} e {@code attachLog} preenche qual
 * {@code LeadIngestionLog} corresponde à reserva — ambos chamados por
 * {@link LeadIngestionService#enqueue}.
 * <p>
 * {@code claim} roda em {@code REQUIRES_NEW} de propósito: o Postgres aborta
 * a transação inteira assim que uma constraint violation acontece, então
 * capturar a exceção e continuar usando a MESMA transação (para, por
 * exemplo, consultar o registro já existente) falharia com "current
 * transaction is aborted". Ao isolar a tentativa de INSERT em sua própria
 * transação, deixando a exceção se propagar (sem capturá-la aqui), o Spring
 * desfaz só essa transação minúscula antes dela chegar ao chamador — a
 * transação principal (criação do log + publicação na fila), que ainda nem
 * começou a escrever nada, continua íntegra para prosseguir ou tentar de
 * novo.
 */
@Service
@RequiredArgsConstructor
public class IngestionIdempotencyService {

    private final IngestionIdempotencyJpaRepository repository;

    /**
     * @throws DataIntegrityViolationException se este (tenantId, channel, externalId) já foi reservado antes —
     *         o chamador deve tratar isso como "evento duplicado", não como erro.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void claim(UUID tenantId, IngestionChannel channel, String externalId) {
        IngestionIdempotencyRecord record = new IngestionIdempotencyRecord();
        record.setTenantId(tenantId);
        record.setChannel(channel);
        record.setExternalId(externalId);
        repository.saveAndFlush(record);
    }

    @Transactional
    public void attachLog(UUID tenantId, IngestionChannel channel, String externalId, UUID ingestionLogId) {
        repository.findByTenantIdAndChannelAndExternalId(tenantId, channel, externalId)
                .ifPresent(record -> record.setIngestionLogId(ingestionLogId));
    }

    @Transactional(readOnly = true)
    public Optional<UUID> findExistingLogId(UUID tenantId, IngestionChannel channel, String externalId) {
        return repository.findByTenantIdAndChannelAndExternalId(tenantId, channel, externalId)
                .map(IngestionIdempotencyRecord::getIngestionLogId);
    }
}

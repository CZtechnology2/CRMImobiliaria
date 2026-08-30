package com.crmimobiliario.infrastructure.persistence;

import com.crmimobiliario.domain.conversation.ChannelInstance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChannelInstanceJpaRepository extends JpaRepository<ChannelInstance, UUID> {

    List<ChannelInstance> findAllByTenantId(UUID tenantId);

    Optional<ChannelInstance> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<ChannelInstance> findByWebhookToken(String webhookToken);

    Optional<ChannelInstance> findByMetaPageId(String metaPageId);

    Optional<ChannelInstance> findByMetaIgBusinessAccountId(String metaIgBusinessAccountId);

    boolean existsByProviderInstanceName(String providerInstanceName);
}

package com.crmimobiliario.realtime;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * "Quem está online agora", em memória, por instância do backend — suficiente
 * enquanto o backend roda em uma única réplica. Escalar horizontalmente exigiria
 * mover isso para Redis (pub/sub ou um hash com TTL), já disponível na stack,
 * no lugar do ConcurrentHashMap local. Um usuário pode ter várias sessões
 * STOMP abertas ao mesmo tempo (várias abas/dispositivos); só é considerado
 * offline quando a última fecha — por isso um contador por usuário, não um
 * booleano.
 */
@Component
public class PresenceRegistry {

    private final Map<UUID, Map<UUID, Integer>> sessionCountByTenantAndUser = new ConcurrentHashMap<>();

    /** @return true se esta foi a primeira sessão do usuário (acabou de ficar online). */
    public synchronized boolean registerConnect(UUID tenantId, UUID userId) {
        Map<UUID, Integer> counts = sessionCountByTenantAndUser.computeIfAbsent(tenantId, t -> new ConcurrentHashMap<>());
        return counts.merge(userId, 1, Integer::sum) == 1;
    }

    /** @return true se esta foi a última sessão do usuário (acabou de ficar offline). */
    public synchronized boolean registerDisconnect(UUID tenantId, UUID userId) {
        Map<UUID, Integer> counts = sessionCountByTenantAndUser.get(tenantId);
        if (counts == null) {
            return false;
        }
        int updated = counts.merge(userId, -1, Integer::sum);
        if (updated <= 0) {
            counts.remove(userId);
            return true;
        }
        return false;
    }

    public Set<UUID> onlineUserIds(UUID tenantId) {
        Map<UUID, Integer> counts = sessionCountByTenantAndUser.get(tenantId);
        return counts == null ? Set.of() : Set.copyOf(counts.keySet());
    }
}

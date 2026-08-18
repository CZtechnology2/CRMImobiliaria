package com.crmimobiliario.infrastructure.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Acesso a {@code client_memory_embeddings} via JdbcTemplate puro, sem
 * entidade JPA: a consulta de similaridade ({@code ORDER BY embedding <=> ?})
 * é terreno de query nativa do pgvector, sem ganho em mapear isso como tipo
 * JPA. Passa pelo mesmo {@code TenantAwareDataSource} usado pelo JPA (bean
 * {@code @Primary} em {@code DataSourceConfig}), então RLS se aplica
 * normalmente desde que {@code TenantContext} esteja setado no momento da
 * chamada.
 */
@Repository
public class ClientMemoryEmbeddingDao {

    private final JdbcTemplate jdbcTemplate;

    public ClientMemoryEmbeddingDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(UUID tenantId, UUID clientId, String content, float[] embedding) {
        jdbcTemplate.update(
                "INSERT INTO client_memory_embeddings (tenant_id, client_id, content, embedding) "
                        + "VALUES (?, ?, ?, CAST(? AS vector))",
                tenantId, clientId, content, toVectorLiteral(embedding));
    }

    public List<String> findSimilar(UUID tenantId, UUID clientId, float[] queryEmbedding, int limit) {
        return jdbcTemplate.queryForList(
                "SELECT content FROM client_memory_embeddings WHERE tenant_id = ? AND client_id = ? "
                        + "ORDER BY embedding <=> CAST(? AS vector) LIMIT ?",
                String.class, tenantId, clientId, toVectorLiteral(queryEmbedding), limit);
    }

    private String toVectorLiteral(float[] embedding) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(embedding[i]);
        }
        return sb.append(']').toString();
    }
}

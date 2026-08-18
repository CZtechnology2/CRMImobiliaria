package com.crmimobiliario.domain.pipeline;

import com.crmimobiliario.domain.lead.LeadSource;
import com.crmimobiliario.domain.property.PropertyType;
import com.crmimobiliario.domain.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Regra de distribuição automática de leads. Regras ativas de um tenant são
 * avaliadas em ordem de {@code priority} pelo LeadDistributionEngine; a
 * primeira que encontrar candidatos elegíveis decide o corretor. Isso
 * permite combinar regras (ex.: uma regra de cidade específica com
 * prioridade alta, e uma regra "pega tudo" round-robin por último).
 */
@Entity
@Table(name = "distribution_rules")
@Getter
@Setter
@NoArgsConstructor
public class DistributionRule {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DistributionStrategy strategy;

    @Column(nullable = false)
    private int priority;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "require_city_match", nullable = false)
    private boolean requireCityMatch;

    @Column(name = "require_availability", nullable = false)
    private boolean requireAvailability;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_filter", length = 20)
    private LeadSource sourceFilter;

    @Enumerated(EnumType.STRING)
    @Column(name = "property_type_filter", length = 20)
    private PropertyType propertyTypeFilter;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    /** Pool explícito de corretores elegíveis; vazio = todos os AGENT ativos do tenant. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "distribution_rule_agents",
            joinColumns = @JoinColumn(name = "rule_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    private Set<User> agents = new HashSet<>();
}

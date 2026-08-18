package com.crmimobiliario.domain.lead;

import com.crmimobiliario.domain.property.PropertyType;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "leads")
@Getter
@Setter
@NoArgsConstructor
public class Lead {

    @Id
    @UuidGenerator
    @Column(columnDefinition = "uuid", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", columnDefinition = "uuid", nullable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private String name;

    private String email;

    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeadSource source;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private LeadChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeadStatus status = LeadStatus.NEW;

    @Column(name = "responsible_user_id", columnDefinition = "uuid")
    private UUID responsibleUserId;

    @Column(name = "client_id", columnDefinition = "uuid")
    private UUID clientId;

    @Column(name = "property_id", columnDefinition = "uuid")
    private UUID propertyId;

    private String interest;

    private String city;

    @Column(length = 2)
    private String state;

    @Column(name = "price_range_min")
    private BigDecimal priceRangeMin;

    @Column(name = "price_range_max")
    private BigDecimal priceRangeMax;

    @Enumerated(EnumType.STRING)
    @Column(name = "property_type_interest", length = 20)
    private PropertyType propertyTypeInterest;

    @Column(name = "bedrooms_interest")
    private Integer bedroomsInterest;

    private Integer score;

    @Column(name = "ai_sell_chance_percent")
    private Integer aiSellChancePercent;

    @Column(name = "ai_score_reasoning", columnDefinition = "text")
    private String aiScoreReasoning;

    @Column(name = "ai_suggested_agent_user_id", columnDefinition = "uuid")
    private UUID aiSuggestedAgentUserId;

    @Column(name = "ai_suggested_agent_reasoning", columnDefinition = "text")
    private String aiSuggestedAgentReasoning;

    @Column(name = "ai_analyzed_at")
    private Instant aiAnalyzedAt;

    @Column(name = "loss_reason")
    private String lossReason;

    @Column(name = "merged_into_id", columnDefinition = "uuid")
    private UUID mergedIntoId;

    @Column(name = "last_contact_at")
    private Instant lastContactAt;

    @Column(name = "next_contact_at")
    private Instant nextContactAt;

    @Column(name = "pipeline_stage_id", columnDefinition = "uuid")
    private UUID pipelineStageId;

    @Column(name = "stage_position")
    private Integer stagePosition;

    @Column(name = "distributed_at")
    private Instant distributedAt;

    @Column(name = "distribution_rule_id", columnDefinition = "uuid")
    private UUID distributionRuleId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "lead_tags",
            joinColumns = @JoinColumn(name = "lead_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id"))
    private Set<Tag> tags = new HashSet<>();
}

package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.ParticipationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "group_participation")
@Getter
@Setter
@NoArgsConstructor
public class GroupParticipation extends BaseEntity {

    @Column(name = "group_buy_id", nullable = false)
    private Long groupBuyId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "demand_id", nullable = false)
    private Long demandId;

    @Column(name = "demand_version_id", nullable = false)
    private Long demandVersionId;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal quantity;

    @Column(name = "withdrawn_qty", nullable = false, precision = 18, scale = 2)
    private BigDecimal withdrawnQty = BigDecimal.ZERO;

    @Column(name = "terms_version", nullable = false)
    private Integer termsVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ParticipationStatus status = ParticipationStatus.ACTIVE;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    @Column(name = "withdrawn_at")
    private Instant withdrawnAt;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;
}

package com.crossborder.procurement.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "quote_acceptance")
@Getter
@Setter
@NoArgsConstructor
public class QuoteAcceptance extends BaseEntity {

    @Column(name = "quote_id", nullable = false)
    private Long quoteId;

    @Column(name = "quote_version_id", nullable = false)
    private Long quoteVersionId;

    @Column(name = "demand_id", nullable = false)
    private Long demandId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "accepted_by", nullable = false)
    private Long acceptedBy;

    @Column(name = "accepted_at", nullable = false)
    private Instant acceptedAt;

    @Column(name = "snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String snapshotJson;

    @Column(name = "follow_up_id")
    private Long followUpId;
}

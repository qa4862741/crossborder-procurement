package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.FeeInclusion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "quote_fee")
@Getter
@Setter
@NoArgsConstructor
public class QuoteFee extends BaseEntity {

    @Column(name = "quote_version_id", nullable = false)
    private Long quoteVersionId;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal amount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private FeeInclusion inclusion;

    @Column(length = 24)
    private String payer;

    @Column(length = 200)
    private String note;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;
}

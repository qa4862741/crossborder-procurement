package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.QuoteStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "quote")
@Getter
@Setter
@NoArgsConstructor
public class Quote extends BaseEntity {

    @Column(name = "quote_no", nullable = false, length = 32)
    private String quoteNo;

    @Column(name = "demand_id", nullable = false)
    private Long demandId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private QuoteStatus status = QuoteStatus.DRAFT;

    @Column(name = "current_version_no", nullable = false)
    private Integer currentVersionNo = 0;

    @Column(name = "current_version_id")
    private Long currentVersionId;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;
}

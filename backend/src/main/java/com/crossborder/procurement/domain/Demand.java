package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.DemandSource;
import com.crossborder.procurement.domain.enums.DemandStatus;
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
@Table(name = "demand")
@Getter
@Setter
@NoArgsConstructor
public class Demand extends BaseEntity {

    @Column(name = "demand_no", nullable = false, length = 32)
    private String demandNo;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private DemandStatus status = DemandStatus.SUBMITTED;

    @Column(name = "current_version_no", nullable = false)
    private Integer currentVersionNo = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DemandSource source = DemandSource.DIRECT;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;
}

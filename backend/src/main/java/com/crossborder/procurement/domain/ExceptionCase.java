package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.CustomerDecision;
import com.crossborder.procurement.domain.enums.ExceptionStatus;
import com.crossborder.procurement.domain.enums.ExceptionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "exception_case")
@Getter
@Setter
@NoArgsConstructor
public class ExceptionCase extends BaseEntity {

    @Column(name = "case_no", nullable = false, length = 32)
    private String caseNo;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "demand_id")
    private Long demandId;

    @Column(name = "follow_up_id")
    private Long followUpId;

    @Column(name = "group_buy_id")
    private Long groupBuyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ExceptionType type;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ExceptionStatus status = ExceptionStatus.OPEN;

    @Column(name = "proposed_solution", columnDefinition = "TEXT")
    private String proposedSolution;

    @Column(name = "solution_changed_terms", nullable = false)
    private boolean solutionChangedTerms;

    @Column(name = "customer_feedback", columnDefinition = "TEXT")
    private String customerFeedback;

    @Enumerated(EnumType.STRING)
    @Column(name = "customer_decision", length = 16)
    private CustomerDecision customerDecision = CustomerDecision.PENDING;

    @Column(name = "owner_id")
    private Long ownerId;

    @Column(name = "owner_name", length = 80)
    private String ownerName;

    @Column(columnDefinition = "TEXT")
    private String resolution;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;
}

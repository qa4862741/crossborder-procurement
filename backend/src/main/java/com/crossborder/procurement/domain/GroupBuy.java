package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.GroupScope;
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
@Table(name = "group_buy")
@Getter
@Setter
@NoArgsConstructor
public class GroupBuy extends BaseEntity {

    @Column(name = "group_no", nullable = false, length = 32)
    private String groupNo;

    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 28)
    private GroupBuyStatus status = GroupBuyStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private GroupScope scope = GroupScope.OVERSEAS;

    @Column(name = "shipping_fee", nullable = false, precision = 18, scale = 2)
    private BigDecimal shippingFee = BigDecimal.ZERO;

    @Column(name = "sku_code", length = 64)
    private String skuCode;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(columnDefinition = "TEXT")
    private String spec;

    @Column(name = "image_attachment_id")
    private Long imageAttachmentId;

    @Column(nullable = false, length = 24)
    private String unit;

    @Column(name = "step_qty", nullable = false, precision = 18, scale = 2)
    private BigDecimal stepQty;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal moq;

    @Column(name = "min_participant_qty", nullable = false, precision = 18, scale = 2)
    private BigDecimal minParticipantQty;

    @Column(name = "price_amount", nullable = false, precision = 18, scale = 4)
    private BigDecimal priceAmount;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "price_terms", columnDefinition = "TEXT")
    private String priceTerms;

    @Column(name = "destination_country", nullable = false, length = 8)
    private String destinationCountry;

    @Column(name = "destination_detail", length = 300)
    private String destinationDetail;

    @Column(name = "deadline_at", nullable = false)
    private Instant deadlineAt;

    @Column(name = "deadline_timezone", nullable = false, length = 64)
    private String deadlineTimezone;

    @Column(name = "exit_rule", columnDefinition = "TEXT")
    private String exitRule;

    @Column(name = "failure_rule", columnDefinition = "TEXT")
    private String failureRule;

    @Column(name = "service_terms", columnDefinition = "TEXT")
    private String serviceTerms;

    @Column(name = "terms_version", nullable = false)
    private Integer termsVersion = 1;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "frozen_total_qty", precision = 18, scale = 2)
    private BigDecimal frozenTotalQty;

    @Column(name = "frozen_participant_count")
    private Integer frozenParticipantCount;

    @Column(name = "frozen_snapshot", columnDefinition = "TEXT")
    private String frozenSnapshot;

    @Column(name = "moq_reached")
    private Boolean moqReached;

    @Column(length = 16)
    private String result;

    @Column(name = "result_reason", length = 500)
    private String resultReason;

    @Column(name = "procurement_paused", nullable = false)
    private boolean procurementPaused;

    @Column(name = "pause_reason", length = 300)
    private String pauseReason;

    @Column(name = "current_effective_qty", precision = 18, scale = 2)
    private BigDecimal currentEffectiveQty;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;
}

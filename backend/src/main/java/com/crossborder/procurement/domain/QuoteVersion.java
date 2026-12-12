package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.QuoteType;
import com.crossborder.procurement.domain.enums.QuoteVersionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "quote_version")
@Getter
@Setter
@NoArgsConstructor
public class QuoteVersion extends BaseEntity {

    @Column(name = "quote_id", nullable = false)
    private Long quoteId;

    @Column(name = "version_no", nullable = false)
    private Integer versionNo;

    @Column(name = "demand_version_id", nullable = false)
    private Long demandVersionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "quote_type", nullable = false, length = 12)
    private QuoteType quoteType = QuoteType.FORMAL;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(columnDefinition = "TEXT")
    private String spec;

    @Column(name = "image_attachment_id")
    private Long imageAttachmentId;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal quantity;

    @Column(nullable = false, length = 24)
    private String unit;

    @Column(name = "unit_price", nullable = false, precision = 18, scale = 4)
    private BigDecimal unitPrice;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "shipping_fee", nullable = false, precision = 18, scale = 2)
    private BigDecimal shippingFee = BigDecimal.ZERO;

    @Column(name = "tax_fee", nullable = false, precision = 18, scale = 2)
    private BigDecimal taxFee = BigDecimal.ZERO;

    @Column(name = "service_fee", nullable = false, precision = 18, scale = 2)
    private BigDecimal serviceFee = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal discount = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "customer_moq", precision = 18, scale = 2)
    private BigDecimal customerMoq;

    @Column(name = "has_unknown_cost", nullable = false)
    private boolean hasUnknownCost;

    @Column(name = "fees_verified", nullable = false)
    private boolean feesVerified;

    @Column(nullable = false, length = 300)
    private String destination;

    @Column(name = "delivery_terms", columnDefinition = "TEXT")
    private String deliveryTerms;

    @Column(name = "lead_time_days")
    private Integer leadTimeDays;

    @Column(name = "valid_until", nullable = false)
    private Instant validUntil;

    @Column(name = "valid_timezone", nullable = false, length = 64)
    private String validTimezone;

    @Column(name = "terms_text", columnDefinition = "TEXT")
    private String termsText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private QuoteVersionStatus status = QuoteVersionStatus.DRAFT;

    @Column(name = "withdraw_reason", length = 300)
    private String withdrawReason;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "superseded_at")
    private Instant supersededAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;
}

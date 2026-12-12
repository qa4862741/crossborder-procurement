package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.ProductStatus;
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

/**
 * Published catalogue item. This is a browsing/reference layer, not a formal
 * quotation: price and MOQ are indicative and a demand must still be quoted by
 * an operator before acceptance.
 */
@Entity
@Table(name = "product")
@Getter
@Setter
@NoArgsConstructor
public class Product extends BaseEntity {

    @Column(name = "product_no", nullable = false, length = 32)
    private String productNo;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 240)
    private String subtitle;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 80)
    private String category;

    @Column(length = 80)
    private String brand;

    @Column(length = 64)
    private String sku;

    @Column(columnDefinition = "TEXT")
    private String spec;

    @Column(nullable = false, length = 24)
    private String unit;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal moq;

    @Column(name = "price_amount", nullable = false, precision = 18, scale = 4)
    private BigDecimal priceAmount;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "price_note", length = 300)
    private String priceNote;

    @Column(name = "image_attachment_id")
    private Long imageAttachmentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ProductStatus status = ProductStatus.DRAFT;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;
}

package com.crossborder.procurement.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "sourcing_record")
@Getter
@Setter
@NoArgsConstructor
public class SourcingRecord extends BaseEntity {

    @Column(name = "demand_id", nullable = false)
    private Long demandId;

    @Column(name = "sku_code", length = 64)
    private String skuCode;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(columnDefinition = "TEXT")
    private String spec;

    @Column(nullable = false, length = 24)
    private String unit;

    @Column(name = "image_attachment_id")
    private Long imageAttachmentId;

    @Column(name = "supplier_ref", length = 160)
    private String supplierRef;

    @Column(name = "cost_amount", precision = 18, scale = 4)
    private BigDecimal costAmount;

    @Column(name = "cost_currency", length = 8)
    private String costCurrency;

    @Column(precision = 18, scale = 2)
    private BigDecimal moq;

    @Column(name = "supply_status", length = 32)
    private String supplyStatus;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;
}

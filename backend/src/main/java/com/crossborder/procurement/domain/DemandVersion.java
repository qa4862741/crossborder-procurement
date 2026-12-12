package com.crossborder.procurement.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "demand_version")
@Getter
@Setter
@NoArgsConstructor
public class DemandVersion extends BaseEntity {

    @Column(name = "demand_id", nullable = false)
    private Long demandId;

    @Column(name = "version_no", nullable = false)
    private Integer versionNo;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 120)
    private String brand;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String spec;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal quantity;

    @Column(nullable = false, length = 24)
    private String unit;

    @Column(name = "destination_country", length = 8)
    private String destinationCountry;

    @Column(name = "destination_city", length = 80)
    private String destinationCity;

    @Column(name = "destination_detail", length = 300)
    private String destinationDetail;

    @Column(name = "shipping_method", length = 32)
    private String shippingMethod;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;
}

package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.CustomerSegment;
import com.crossborder.procurement.domain.enums.CustomerStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "customer")
@Getter
@Setter
@NoArgsConstructor
public class Customer extends BaseEntity {

    @Column(nullable = false, length = 32)
    private String code;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(name = "contact_name", length = 80)
    private String contactName;

    @Column(name = "contact_channel", length = 160)
    private String contactChannel;

    @Column(nullable = false, length = 8)
    private String country;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private CustomerSegment segment;

    @Column(nullable = false, length = 64)
    private String timezone = "Europe/Istanbul";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CustomerStatus status = CustomerStatus.ACTIVE;
}

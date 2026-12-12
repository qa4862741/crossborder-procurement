package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.FollowUpSource;
import com.crossborder.procurement.domain.enums.FollowUpStage;
import com.crossborder.procurement.domain.enums.QcResult;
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
@Table(name = "follow_up_order")
@Getter
@Setter
@NoArgsConstructor
public class FollowUpOrder extends BaseEntity {

    @Column(name = "order_no", nullable = false, length = 32)
    private String orderNo;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "demand_id", nullable = false)
    private Long demandId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 12)
    private FollowUpSource sourceType;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Column(name = "group_buy_id")
    private Long groupBuyId;

    @Column(name = "snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String snapshotJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private FollowUpStage stage = FollowUpStage.PENDING_VERIFICATION;

    @Column(name = "procurement_policy_ok", nullable = false)
    private boolean procurementPolicyOk;

    @Column(name = "payment_verified", nullable = false)
    private boolean paymentVerified;

    @Column(name = "goods_locked", nullable = false)
    private boolean goodsLocked;

    @Column(name = "procurement_released", nullable = false)
    private boolean procurementReleased;

    @Enumerated(EnumType.STRING)
    @Column(name = "qc_result", length = 16)
    private QcResult qcResult;

    @Column(name = "qc_checked_at")
    private Instant qcCheckedAt;

    @Column(name = "qc_note", columnDefinition = "TEXT")
    private String qcNote;

    @Column(name = "qc_attachment_id")
    private Long qcAttachmentId;

    @Column(length = 80)
    private String carrier;

    @Column(name = "tracking_no", length = 120)
    private String trackingNo;

    @Column(name = "shipped_at")
    private Instant shippedAt;

    @Column(name = "delivery_note", columnDefinition = "TEXT")
    private String deliveryNote;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason", length = 300)
    private String cancelReason;

    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;
}

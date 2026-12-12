package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.FollowUpStage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "follow_up_event")
@Getter
@Setter
@NoArgsConstructor
public class FollowUpEvent extends BaseEntity {

    @Column(name = "follow_up_id", nullable = false)
    private Long followUpId;

    @Column(nullable = false, length = 32)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_stage", length = 24)
    private FollowUpStage fromStage;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_stage", length = 24)
    private FollowUpStage toStage;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "operator_id", nullable = false)
    private Long operatorId;

    @Column(name = "operator_name", nullable = false, length = 80)
    private String operatorName;
}

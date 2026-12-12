package com.crossborder.procurement.domain;

import com.crossborder.procurement.domain.enums.MessageAuthorType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "demand_message")
@Getter
@Setter
@NoArgsConstructor
public class DemandMessage extends BaseEntity {

    @Column(name = "demand_id", nullable = false)
    private Long demandId;

    @Enumerated(EnumType.STRING)
    @Column(name = "author_type", nullable = false, length = 16)
    private MessageAuthorType authorType;

    @Column(name = "author_id", nullable = false)
    private Long authorId;

    @Column(name = "author_name", nullable = false, length = 80)
    private String authorName;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "internal_only", nullable = false)
    private boolean internalOnly;
}

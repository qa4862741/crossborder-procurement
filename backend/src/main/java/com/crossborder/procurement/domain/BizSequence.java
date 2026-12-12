package com.crossborder.procurement.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "biz_sequence")
@Getter
@Setter
@NoArgsConstructor
public class BizSequence {

    @Id
    @Column(name = "seq_name", length = 32)
    private String name;

    @Column(name = "next_val", nullable = false)
    private long nextVal;
}

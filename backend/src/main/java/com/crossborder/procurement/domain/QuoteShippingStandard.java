package com.crossborder.procurement.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Operations' shipping standard for a quote, available once the customer has
 * accepted the quote. Attachments are owned through
 * {@link com.crossborder.procurement.domain.enums.AttachmentOwnerType#QUOTE_SHIPPING_STANDARD}
 * with this row's id as owner id.
 */
@Entity
@Table(name = "quote_shipping_standard")
@Getter
@Setter
@NoArgsConstructor
public class QuoteShippingStandard extends BaseEntity {

    @Column(name = "quote_id", nullable = false, unique = true)
    private Long quoteId;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "uploaded_by", nullable = false)
    private Long uploadedBy;

    @Column(name = "uploaded_by_name", nullable = false, length = 80)
    private String uploadedByName;
}

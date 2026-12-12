package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.domain.Quote;
import com.crossborder.procurement.domain.QuoteShippingStandard;
import com.crossborder.procurement.domain.enums.AttachmentOwnerType;
import com.crossborder.procurement.domain.enums.QuoteStatus;
import com.crossborder.procurement.repo.QuoteShippingStandardRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.web.dto.QuoteDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class QuoteShippingStandardService {

    private final QuoteShippingStandardRepository shippingStandardRepository;
    private final QuoteAssembler assembler;
    private final AttachmentService attachmentService;
    private final AuditService auditService;
    private final AccessService accessService;

    /**
     * Creates or replaces the shipping standard for an accepted quote. The
     * uploaded-by fields always point at the operator who saved the current
     * content; created_at keeps the first upload time.
     */
    @Transactional
    public QuoteDtos.ShippingStandardView save(AuthUser staff, Long quoteId,
                                               QuoteDtos.ShippingStandardSaveRequest request) {
        Quote quote = accessService.staffQuote(quoteId);
        if (quote.getStatus() != QuoteStatus.ACCEPTED) {
            throw ApiException.unprocessable("QUOTE_NOT_ACCEPTED",
                    "仅客户已接受(ACCEPTED)的报价可以上传出货标准");
        }
        QuoteDtos.ShippingStandardView before = assembler.shippingStandard(quote);
        QuoteShippingStandard standard = shippingStandardRepository.findByQuoteId(quoteId)
                .orElseGet(QuoteShippingStandard::new);
        standard.setQuoteId(quoteId);
        standard.setNote(request.note() == null ? null : request.note().trim());
        standard.setUploadedBy(staff.id());
        standard.setUploadedByName(staff.displayName());
        standard = shippingStandardRepository.save(standard);
        attachmentService.sync(request.attachmentIds(), AttachmentOwnerType.QUOTE_SHIPPING_STANDARD,
                standard.getId(), staff);
        QuoteDtos.ShippingStandardView after = assembler.shippingStandard(quote);
        auditService.log("QUOTE_SHIPPING_STANDARD_SAVE", "QUOTE", quoteId, before, after,
                "standardId=" + standard.getId() + " attachments=" + after.attachments().size());
        return after;
    }
}

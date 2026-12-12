package com.crossborder.procurement.service;

import com.crossborder.procurement.domain.Quote;
import com.crossborder.procurement.domain.QuoteFee;
import com.crossborder.procurement.domain.QuoteVersion;
import com.crossborder.procurement.repo.QuoteFeeRepository;
import com.crossborder.procurement.repo.QuoteVersionRepository;
import com.crossborder.procurement.web.dto.QuoteDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class QuoteAssembler {

    private final QuoteVersionRepository versionRepository;
    private final QuoteFeeRepository feeRepository;
    private final AttachmentService attachmentService;

    public QuoteDtos.Detail detail(Quote quote) {
        List<QuoteVersion> versions = versionRepository.findByQuoteIdOrderByVersionNoDesc(quote.getId());
        QuoteDtos.VersionView current = versions.stream()
                .filter(version -> version.getId().equals(quote.getCurrentVersionId()))
                .findFirst()
                .map(this::view)
                .orElse(null);
        List<QuoteDtos.VersionView> history = versions.stream().map(this::view).toList();
        return new QuoteDtos.Detail(quote.getId(), quote.getQuoteNo(), quote.getDemandId(),
                quote.getStatus().name(), quote.getCurrentVersionNo(), current, history);
    }

    public QuoteDtos.VersionView view(QuoteVersion version) {
        List<QuoteDtos.FeeView> fees = feeRepository
                .findByQuoteVersionIdOrderBySortOrderAscIdAsc(version.getId()).stream()
                .map(this::feeView)
                .toList();
        String imageUrl = version.getImageAttachmentId() == null ? null
                : attachmentService.publicUrl(version.getImageAttachmentId());
        return new QuoteDtos.VersionView(
                version.getId(), version.getVersionNo(), version.getQuoteType().name(),
                version.getProductName(), version.getSpec(), version.getImageAttachmentId(), imageUrl,
                version.getQuantity(), version.getUnit(), version.getUnitPrice(), version.getSubtotal(),
                version.getShippingFee(), version.getTaxFee(), version.getServiceFee(), version.getDiscount(),
                version.getTotalAmount(), version.getCurrency(), version.getCustomerMoq(),
                version.isHasUnknownCost(), version.isFeesVerified(), version.getDestination(),
                version.getDeliveryTerms(), version.getLeadTimeDays(), version.getValidUntil(),
                version.getValidTimezone(), version.getTermsText(), version.getStatus().name(),
                version.getWithdrawReason(), version.getPublishedAt(), fees);
    }

    private QuoteDtos.FeeView feeView(QuoteFee fee) {
        return new QuoteDtos.FeeView(fee.getId(), fee.getName(), fee.getAmount(),
                fee.getInclusion().name(), fee.getPayer(), fee.getNote());
    }
}

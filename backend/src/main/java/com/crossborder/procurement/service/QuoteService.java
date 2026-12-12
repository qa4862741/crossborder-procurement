package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.DemandMessage;
import com.crossborder.procurement.domain.DemandVersion;
import com.crossborder.procurement.domain.FollowUpOrder;
import com.crossborder.procurement.domain.GroupParticipation;
import com.crossborder.procurement.domain.Quote;
import com.crossborder.procurement.domain.QuoteAcceptance;
import com.crossborder.procurement.domain.QuoteFee;
import com.crossborder.procurement.domain.QuoteVersion;
import com.crossborder.procurement.domain.enums.DemandStatus;
import com.crossborder.procurement.domain.enums.FeeInclusion;
import com.crossborder.procurement.domain.enums.FollowUpSource;
import com.crossborder.procurement.domain.enums.FollowUpStage;
import com.crossborder.procurement.domain.enums.MessageAuthorType;
import com.crossborder.procurement.domain.enums.NotificationType;
import com.crossborder.procurement.domain.enums.ParticipationStatus;
import com.crossborder.procurement.domain.enums.QuoteStatus;
import com.crossborder.procurement.domain.enums.QuoteType;
import com.crossborder.procurement.domain.enums.QuoteVersionStatus;
import com.crossborder.procurement.repo.CustomerRepository;
import com.crossborder.procurement.repo.DemandMessageRepository;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.DemandVersionRepository;
import com.crossborder.procurement.repo.FollowUpOrderRepository;
import com.crossborder.procurement.repo.GroupParticipationRepository;
import com.crossborder.procurement.repo.QuoteAcceptanceRepository;
import com.crossborder.procurement.repo.QuoteFeeRepository;
import com.crossborder.procurement.repo.QuoteRepository;
import com.crossborder.procurement.repo.QuoteVersionRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.web.dto.QuoteDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class QuoteService {

    private final DemandRepository demandRepository;
    private final DemandVersionRepository demandVersionRepository;
    private final DemandMessageRepository messageRepository;
    private final QuoteRepository quoteRepository;
    private final QuoteVersionRepository quoteVersionRepository;
    private final QuoteFeeRepository feeRepository;
    private final QuoteAcceptanceRepository acceptanceRepository;
    private final FollowUpOrderRepository followUpOrderRepository;
    private final GroupParticipationRepository participationRepository;
    private final CustomerRepository customerRepository;
    private final QuoteAssembler assembler;
    private final AttachmentService attachmentService;
    private final NumberGenerator numberGenerator;
    private final SnapshotService snapshotService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final AccessService accessService;
    private final IdempotencyService idempotencyService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public QuoteDtos.Detail customerDetail(AuthUser user, Long quoteId) {
        Quote quote = accessService.customerQuote(quoteId, user);
        // Shipping standards are only exposed to the customer once the quote is accepted.
        return assembler.detail(quote, quote.getStatus() == QuoteStatus.ACCEPTED);
    }

    @Transactional(readOnly = true)
    public QuoteDtos.Detail staffDetail(Long quoteId) {
        return assembler.detail(accessService.staffQuote(quoteId));
    }

    @Transactional
    public QuoteDtos.Detail createDraft(AuthUser staff, Long demandId, QuoteDtos.SaveRequest request) {
        Demand demand = demandRepository.findByIdForUpdate(demandId)
                .orElseThrow(() -> ApiException.notFound("需求不存在"));
        if (demand.getStatus() == DemandStatus.CANCELLED || demand.getStatus() == DemandStatus.COMPLETED
                || demand.getStatus() == DemandStatus.CLOSED_LOST) {
            throw ApiException.conflict("DEMAND_CLOSED", "需求已结束，不能报价");
        }
        if (acceptanceRepository.findByDemandId(demandId).isPresent()) {
            throw ApiException.conflict("DEMAND_ACCEPTED", "需求已接受报价，如需变更请创建变更方案");
        }
        DemandVersion demandVersion = demandVersionRepository
                .findByDemandIdAndVersionNo(demandId, demand.getCurrentVersionNo())
                .orElseThrow(() -> ApiException.notFound("需求版本不存在"));

        Quote quote = quoteRepository.findByDemandIdForUpdate(demandId).orElse(null);
        int nextVersion = 1;
        boolean firstVersion = quote == null;
        if (quote == null) {
            quote = new Quote();
            quote.setQuoteNo(numberGenerator.next("QT"));
            quote.setDemandId(demandId);
            quote.setStatus(QuoteStatus.DRAFT);
            quote.setCurrentVersionNo(0);
            quote = quoteRepository.save(quote);
        } else {
            if (quote.getStatus() == QuoteStatus.ACCEPTED) {
                throw ApiException.conflict("DEMAND_ACCEPTED", "报价已被接受");
            }
            int latest = quoteVersionRepository.findFirstByQuoteIdOrderByVersionNoDesc(quote.getId())
                    .map(QuoteVersion::getVersionNo).orElse(0);
            if (quoteVersionRepository.findByQuoteIdAndVersionNo(quote.getId(), latest)
                    .map(version -> version.getStatus() == QuoteVersionStatus.DRAFT).orElse(false)) {
                throw ApiException.conflict("DRAFT_EXISTS", "已有草稿版本，请先编辑或发布该草稿");
            }
            nextVersion = latest + 1;
        }

        QuoteVersion version = new QuoteVersion();
        version.setQuoteId(quote.getId());
        version.setVersionNo(nextVersion);
        version.setDemandVersionId(demandVersion.getId());
        version.setStatus(QuoteVersionStatus.DRAFT);
        version.setCreatedBy(staff.id());
        applyVersion(version, request);
        quoteVersionRepository.save(version);
        saveFees(version.getId(), request.fees());

        if (firstVersion) {
            quote.setCurrentVersionNo(nextVersion);
            quote.setCurrentVersionId(version.getId());
            quote.setStatus(QuoteStatus.DRAFT);
            quoteRepository.save(quote);
        }
        auditService.log("QUOTE_DRAFT_CREATE", "QUOTE", quote.getId(), null,
                assembler.view(version), "demandNo=" + demand.getDemandNo());
        return assembler.detail(quote);
    }

    @Transactional
    public QuoteDtos.Detail updateDraft(AuthUser staff, Long quoteId, QuoteDtos.SaveRequest request) {
        Quote quote = quoteRepository.findByIdForUpdate(quoteId)
                .orElseThrow(() -> ApiException.notFound("报价不存在"));
        if (quote.getStatus() == QuoteStatus.ACCEPTED) {
            throw ApiException.conflict("QUOTE_ACCEPTED", "已接受的报价不能修改");
        }
        QuoteVersion version = quoteVersionRepository.findFirstByQuoteIdOrderByVersionNoDesc(quoteId)
                .orElseThrow(() -> ApiException.notFound("报价版本不存在"));
        if (version.getStatus() != QuoteVersionStatus.DRAFT) {
            throw ApiException.conflict("NOT_DRAFT", "只有草稿版本可以修改，请新建版本");
        }
        applyVersion(version, request);
        quoteVersionRepository.save(version);
        saveFees(version.getId(), request.fees());
        auditService.log("QUOTE_DRAFT_UPDATE", "QUOTE", quoteId, null, assembler.view(version),
                "version=" + version.getVersionNo());
        return assembler.detail(quote);
    }

    @Transactional
    public QuoteDtos.Detail publish(AuthUser staff, Long quoteId) {
        Quote quote = quoteRepository.findByIdForUpdate(quoteId)
                .orElseThrow(() -> ApiException.notFound("报价不存在"));
        Demand demand = demandRepository.findByIdForUpdate(quote.getDemandId())
                .orElseThrow(() -> ApiException.notFound("需求不存在"));
        QuoteVersion version = quoteVersionRepository.findFirstByQuoteIdOrderByVersionNoDesc(quoteId)
                .orElseThrow(() -> ApiException.notFound("报价版本不存在"));
        if (version.getStatus() != QuoteVersionStatus.DRAFT) {
            throw ApiException.conflict("NOT_DRAFT", "只有草稿可以发布");
        }
        DemandVersion demandVersion = demandVersionRepository.findById(version.getDemandVersionId())
                .orElseThrow(() -> ApiException.notFound("需求版本不存在"));
        if (!demandVersion.getVersionNo().equals(demand.getCurrentVersionNo())) {
            throw ApiException.conflict("DEMAND_CHANGED", "需求条件已变化，请基于最新需求版本重新制作报价");
        }
        if (!isQuotable(demandVersion)) {
            throw ApiException.unprocessable("DEMAND_INCOMPLETE", "规格、数量、单位或目的地未补齐，不能发布正式报价");
        }
        validateForPublish(version);

        if (quote.getCurrentVersionId() != null) {
            QuoteVersion previous = quoteVersionRepository.findById(quote.getCurrentVersionId()).orElse(null);
            if (previous != null && previous.getStatus() == QuoteVersionStatus.SENT) {
                previous.setStatus(QuoteVersionStatus.SUPERSEDED);
                previous.setSupersededAt(clock.instant());
                quoteVersionRepository.save(previous);
            }
        }

        version.setStatus(QuoteVersionStatus.SENT);
        version.setPublishedAt(clock.instant());
        quoteVersionRepository.save(version);

        quote.setStatus(QuoteStatus.SENT);
        quote.setCurrentVersionNo(version.getVersionNo());
        quote.setCurrentVersionId(version.getId());
        quoteRepository.save(quote);

        demand.setStatus(DemandStatus.QUOTED);
        demandRepository.save(demand);

        auditService.log("QUOTE_PUBLISH", "QUOTE", quoteId, null, assembler.view(version),
                "version=" + version.getVersionNo());
        notificationService.notifyCustomer(demand.getCustomerId(), NotificationType.QUOTE_ISSUED,
                "收到新的正式报价 " + quote.getQuoteNo(),
                "商品：" + version.getProductName() + "，总额 " + version.getCurrency() + " "
                        + version.getTotalAmount() + "，有效期至 " + version.getValidUntil(),
                "QUOTE", quoteId, "/quotes/" + quoteId);
        return assembler.detail(quote);
    }

    @Transactional
    public QuoteDtos.Detail withdraw(AuthUser staff, Long quoteId, String reason) {
        Quote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> ApiException.notFound("报价不存在"));
        Demand demand = demandRepository.findByIdForUpdate(quote.getDemandId())
                .orElseThrow(() -> ApiException.notFound("需求不存在"));
        quote = quoteRepository.findByIdForUpdate(quoteId).orElseThrow(() -> ApiException.notFound("报价不存在"));
        if (quote.getStatus() != QuoteStatus.SENT) {
            throw ApiException.conflict("QUOTE_NOT_SENT", "只有已发出的报价可以撤回");
        }
        QuoteVersion version = quoteVersionRepository.findById(quote.getCurrentVersionId())
                .orElseThrow(() -> ApiException.notFound("报价版本不存在"));
        version.setStatus(QuoteVersionStatus.WITHDRAWN);
        version.setWithdrawReason(reason);
        quoteVersionRepository.save(version);
        quote.setStatus(QuoteStatus.WITHDRAWN);
        quoteRepository.save(quote);
        demand.setStatus(DemandStatus.PROCESSING);
        demandRepository.save(demand);
        auditService.log("QUOTE_WITHDRAW", "QUOTE", quoteId, null, reason, "version=" + version.getVersionNo());
        notificationService.notifyCustomer(demand.getCustomerId(), NotificationType.QUOTE_WITHDRAWN,
                "报价已撤回 " + quote.getQuoteNo(), reason, "QUOTE", quoteId, "/demands/" + demand.getId());
        return assembler.detail(quote);
    }

    @Transactional
    public QuoteDtos.AcceptanceView accept(AuthUser user, Long quoteId, QuoteDtos.AcceptRequest request,
                                           String idempotencyKey) {
        return idempotencyService.execute("quote:accept", idempotencyKey, request,
                QuoteDtos.AcceptanceView.class, () -> doAccept(user, quoteId, request));
    }

    private QuoteDtos.AcceptanceView doAccept(AuthUser user, Long quoteId, QuoteDtos.AcceptRequest request) {
        Quote quoteRef = quoteRepository.findById(quoteId)
                .orElseThrow(() -> ApiException.notFound("报价不存在或无权访问"));
        Demand demand = demandRepository.findByIdForUpdate(quoteRef.getDemandId())
                .orElseThrow(() -> ApiException.notFound("需求不存在或无权访问"));
        if (!demand.getCustomerId().equals(user.customerId())) {
            throw ApiException.notFound("报价不存在或无权访问");
        }
        Quote quote = quoteRepository.findByIdForUpdate(quoteId)
                .orElseThrow(() -> ApiException.notFound("报价不存在或无权访问"));

        QuoteAcceptance existing = acceptanceRepository.findByDemandId(demand.getId()).orElse(null);
        if (existing != null) {
            return acceptanceView(existing);
        }
        if (quote.getStatus() != QuoteStatus.SENT) {
            throw ApiException.conflict("QUOTE_NOT_ACCEPTABLE",
                    "该报价当前不可接受，状态为 " + quote.getStatus().name());
        }
        QuoteVersion version = quoteVersionRepository.findByQuoteIdAndVersionNo(quoteId, request.versionNo())
                .orElseThrow(() -> ApiException.conflict("QUOTE_VERSION_NOT_FOUND", "报价版本不存在"));
        if (quote.getCurrentVersionId() == null || !quote.getCurrentVersionId().equals(version.getId())) {
            throw ApiException.conflict("QUOTE_SUPERSEDED", "该版本已被新版本替代，请查看最新报价");
        }
        if (version.getStatus() != QuoteVersionStatus.SENT) {
            throw ApiException.conflict("QUOTE_VERSION_CLOSED",
                    "该报价版本状态为 " + version.getStatus().name() + "，不能接受");
        }
        if (!demand.getCurrentVersionNo().equals(request.expectedDemandVersionNo())) {
            throw ApiException.conflict("DEMAND_CHANGED", "需求已更新，请刷新后重新确认");
        }
        DemandVersion demandVersion = demandVersionRepository.findById(version.getDemandVersionId())
                .orElseThrow(() -> ApiException.notFound("需求版本不存在"));
        if (!demandVersion.getVersionNo().equals(demand.getCurrentVersionNo())) {
            throw ApiException.conflict("DEMAND_CHANGED", "报价基于旧需求版本，不能接受");
        }
        if (!version.getValidUntil().isAfter(clock.instant())) {
            throw ApiException.unprocessable("QUOTE_EXPIRED", "报价已过期，请申请重新报价");
        }
        if (version.getQuoteType() != QuoteType.FORMAL) {
            throw ApiException.unprocessable("QUOTE_NOT_FORMAL", "预算估算不能作为正式方案接受");
        }
        if (!version.isFeesVerified() || version.isHasUnknownCost()) {
            throw ApiException.unprocessable("QUOTE_FEES_UNVERIFIED", "报价中仍有未核实费用，不能接受");
        }
        if (version.getCustomerMoq() != null
                && version.getQuantity().compareTo(version.getCustomerMoq()) < 0) {
            throw ApiException.unprocessable("MOQ_NOT_MET",
                    "当前数量未达到直接采购 MOQ " + version.getCustomerMoq() + " " + version.getUnit()
                            + "，请参与拼单或调整数量");
        }
        List<GroupParticipation> participations = participationRepository
                .findByDemandIdOrderByIdDesc(demand.getId());
        if (participations.stream().anyMatch(p -> p.getStatus() == ParticipationStatus.ACTIVE)) {
            throw ApiException.conflict("CHANNEL_CONFLICT",
                    "该需求已登记拼单意向，请先退出拼单再接受直接采购方案");
        }

        Customer customer = customerRepository.findById(user.customerId())
                .orElseThrow(() -> ApiException.notFound("客户主体不存在"));
        Instant now = clock.instant();
        String snapshot = snapshotService.quoteSnapshot(demand, demandVersion, customer, version);

        QuoteAcceptance acceptance = new QuoteAcceptance();
        acceptance.setQuoteId(quoteId);
        acceptance.setQuoteVersionId(version.getId());
        acceptance.setDemandId(demand.getId());
        acceptance.setCustomerId(user.customerId());
        acceptance.setAcceptedBy(user.id());
        acceptance.setAcceptedAt(now);
        acceptance.setSnapshotJson(snapshot);
        acceptance = acceptanceRepository.save(acceptance);

        FollowUpOrder followUp = new FollowUpOrder();
        followUp.setOrderNo(numberGenerator.next("FU"));
        followUp.setCustomerId(user.customerId());
        followUp.setDemandId(demand.getId());
        followUp.setSourceType(FollowUpSource.QUOTE);
        followUp.setSourceId(acceptance.getId());
        followUp.setSnapshotJson(snapshot);
        followUp.setStage(FollowUpStage.PENDING_VERIFICATION);
        followUp = followUpOrderRepository.save(followUp);
        acceptance.setFollowUpId(followUp.getId());
        acceptanceRepository.save(acceptance);

        version.setStatus(QuoteVersionStatus.ACCEPTED);
        version.setAcceptedAt(now);
        quoteVersionRepository.save(version);
        quote.setStatus(QuoteStatus.ACCEPTED);
        quoteRepository.save(quote);
        demand.setStatus(DemandStatus.INTENT_CONFIRMED);
        demandRepository.save(demand);

        auditService.log("QUOTE_ACCEPT", "QUOTE", quoteId, null,
                assembler.view(version), "followUp=" + followUp.getOrderNo());
        notificationService.notifyCustomer(user.customerId(), NotificationType.QUOTE_ACCEPTED,
                "采购意向已确认", "报价 " + quote.getQuoteNo() + " V" + version.getVersionNo()
                        + " 已确认，运营将核实采购条件。该确认不代表已付款或已锁货。",
                "FOLLOW_UP", followUp.getId(), "/follow-ups/" + followUp.getId());
        notificationService.notifyOperators(NotificationType.QUOTE_ACCEPTED,
                "客户已接受报价 " + quote.getQuoteNo(),
                "跟进单 " + followUp.getOrderNo() + " 待业务核实",
                "FOLLOW_UP", followUp.getId(), "/admin/follow-ups/" + followUp.getId());
        return acceptanceView(acceptance);
    }

    @Transactional
    public void requestAdjustment(AuthUser user, Long quoteId, String note) {
        Quote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> ApiException.notFound("报价不存在或无权访问"));
        Demand demand = demandRepository.findByIdForUpdate(quote.getDemandId())
                .orElseThrow(() -> ApiException.notFound("需求不存在或无权访问"));
        if (!demand.getCustomerId().equals(user.customerId())) {
            throw ApiException.notFound("报价不存在或无权访问");
        }
        quote = quoteRepository.findByIdForUpdate(quoteId).orElseThrow(() -> ApiException.notFound("报价不存在"));
        if (quote.getStatus() != QuoteStatus.SENT) {
            throw ApiException.conflict("QUOTE_NOT_SENT", "该报价当前不可调整");
        }
        QuoteVersion version = quoteVersionRepository.findById(quote.getCurrentVersionId())
                .orElseThrow(() -> ApiException.notFound("报价版本不存在"));
        version.setStatus(QuoteVersionStatus.WITHDRAWN);
        version.setWithdrawReason("客户请求调整：" + note);
        quoteVersionRepository.save(version);
        quote.setStatus(QuoteStatus.WITHDRAWN);
        quoteRepository.save(quote);
        demand.setStatus(DemandStatus.PROCESSING);
        demandRepository.save(demand);

        DemandMessage message = customerMessage(user, demand, "请求调整报价：" + note);
        messageRepository.save(message);
        auditService.log("QUOTE_ADJUST_REQUEST", "QUOTE", quoteId, null, note);
        notificationService.notifyOperators(NotificationType.QUOTE_WITHDRAWN,
                "客户请求调整报价 " + quote.getQuoteNo(), note,
                "DEMAND", demand.getId(), "/admin/demands/" + demand.getId());
    }

    @Transactional
    public void decline(AuthUser user, Long quoteId, String reason) {
        Quote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> ApiException.notFound("报价不存在或无权访问"));
        Demand demand = demandRepository.findByIdForUpdate(quote.getDemandId())
                .orElseThrow(() -> ApiException.notFound("需求不存在或无权访问"));
        if (!demand.getCustomerId().equals(user.customerId())) {
            throw ApiException.notFound("报价不存在或无权访问");
        }
        quote = quoteRepository.findByIdForUpdate(quoteId).orElseThrow(() -> ApiException.notFound("报价不存在"));
        if (quote.getStatus() != QuoteStatus.SENT) {
            throw ApiException.conflict("QUOTE_NOT_SENT", "该报价当前不可放弃");
        }
        QuoteVersion version = quoteVersionRepository.findById(quote.getCurrentVersionId())
                .orElseThrow(() -> ApiException.notFound("报价版本不存在"));
        version.setStatus(QuoteVersionStatus.WITHDRAWN);
        version.setWithdrawReason("客户放弃" + (reason == null ? "" : "：" + reason));
        quoteVersionRepository.save(version);
        quote.setStatus(QuoteStatus.WITHDRAWN);
        quoteRepository.save(quote);
        demand.setStatus(DemandStatus.CLOSED_LOST);
        demandRepository.save(demand);
        auditService.log("QUOTE_DECLINE", "QUOTE", quoteId, null, reason);
        notificationService.notifyOperators(NotificationType.QUOTE_WITHDRAWN,
                "客户放弃报价 " + quote.getQuoteNo(), reason,
                "DEMAND", demand.getId(), "/admin/demands/" + demand.getId());
    }

    private void applyVersion(QuoteVersion version, QuoteDtos.SaveRequest request) {
        version.setQuoteType(parseType(request.quoteType()));
        version.setProductName(request.productName().trim());
        version.setSpec(request.spec());
        version.setImageAttachmentId(request.imageAttachmentId());
        version.setQuantity(request.quantity());
        version.setUnit(request.unit().trim());
        version.setUnitPrice(scale4(request.unitPrice()));
        version.setShippingFee(scale2(request.shippingFee()));
        version.setTaxFee(scale2(request.taxFee()));
        version.setServiceFee(scale2(request.serviceFee()));
        version.setDiscount(scale2(request.discount()));
        BigDecimal subtotal = scale2(request.unitPrice().multiply(request.quantity()));
        BigDecimal total = subtotal.add(version.getShippingFee()).add(version.getTaxFee())
                .add(version.getServiceFee()).subtract(version.getDiscount());
        if (total.compareTo(BigDecimal.ZERO) < 0) {
            throw ApiException.badRequest("TOTAL_NEGATIVE", "报价总额不能为负数");
        }
        version.setSubtotal(subtotal);
        version.setTotalAmount(scale2(total));
        version.setCurrency(request.currency().trim().toUpperCase());
        version.setCustomerMoq(request.customerMoq() == null ? null : scale2(request.customerMoq()));
        version.setHasUnknownCost(request.hasUnknownCost());
        version.setFeesVerified(request.feesVerified());
        version.setDestination(request.destination().trim());
        version.setDeliveryTerms(request.deliveryTerms());
        version.setLeadTimeDays(request.leadTimeDays());
        version.setValidUntil(request.validUntil());
        version.setValidTimezone(request.validTimezone());
        version.setTermsText(request.termsText());
    }

    private void validateForPublish(QuoteVersion version) {
        if (!version.getValidUntil().isAfter(clock.instant())) {
            throw ApiException.unprocessable("QUOTE_VALIDITY_INVALID", "报价有效期必须晚于当前时间");
        }
        if (version.getQuoteType() == QuoteType.FORMAL) {
            if (!version.isFeesVerified() || version.isHasUnknownCost()) {
                throw ApiException.unprocessable("QUOTE_FEES_UNVERIFIED",
                        "正式报价的必要费用未核实，只能保存为预算估算");
            }
            if (version.getTotalAmount() == null || version.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw ApiException.unprocessable("QUOTE_TOTAL_INVALID", "正式报价总额必须大于 0");
            }
        }
    }

    private void saveFees(Long quoteVersionId, List<QuoteDtos.FeeInput> fees) {
        if (fees == null) {
            return;
        }
        List<QuoteFee> existing = feeRepository.findByQuoteVersionIdOrderBySortOrderAscIdAsc(quoteVersionId);
        feeRepository.deleteAll(existing);
        int order = 0;
        for (QuoteDtos.FeeInput input : fees) {
            QuoteFee fee = new QuoteFee();
            fee.setQuoteVersionId(quoteVersionId);
            fee.setName(input.name().trim());
            fee.setAmount(scale4(input.amount()));
            fee.setInclusion(parseInclusion(input.inclusion()));
            fee.setPayer(input.payer());
            fee.setNote(input.note());
            fee.setSortOrder(order++);
            feeRepository.save(fee);
        }
    }

    private QuoteDtos.AcceptanceView acceptanceView(QuoteAcceptance acceptance) {
        QuoteVersion version = quoteVersionRepository.findById(acceptance.getQuoteVersionId()).orElse(null);
        FollowUpOrder followUp = acceptance.getFollowUpId() == null ? null
                : followUpOrderRepository.findById(acceptance.getFollowUpId()).orElse(null);
        return new QuoteDtos.AcceptanceView(acceptance.getId(), acceptance.getQuoteId(),
                version == null ? null : version.getVersionNo(),
                version == null ? null : version.getProductName(),
                version == null ? null : version.getQuantity(),
                version == null ? null : version.getUnit(),
                version == null ? null : version.getTotalAmount(),
                version == null ? null : version.getCurrency(),
                acceptance.getAcceptedAt(), acceptance.getFollowUpId(),
                followUp == null ? null : followUp.getStage().name());
    }

    private DemandMessage customerMessage(AuthUser user, Demand demand, String content) {
        DemandMessage message = new DemandMessage();
        message.setDemandId(demand.getId());
        message.setAuthorType(MessageAuthorType.CUSTOMER);
        message.setAuthorId(user.id());
        message.setAuthorName(user.displayName());
        message.setContent(content);
        message.setInternalOnly(false);
        return message;
    }

    private boolean isQuotable(DemandVersion version) {
        return version != null
                && version.getSpec() != null && !version.getSpec().isBlank()
                && version.getQuantity() != null && version.getQuantity().compareTo(BigDecimal.ZERO) > 0
                && version.getUnit() != null && !version.getUnit().isBlank()
                && version.getDestinationCountry() != null && !version.getDestinationCountry().isBlank();
    }

    private QuoteType parseType(String value) {
        try {
            return QuoteType.valueOf(value.trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("QUOTE_TYPE_INVALID", "报价类型只能是 FORMAL 或 BUDGET");
        }
    }

    private FeeInclusion parseInclusion(String value) {
        try {
            return FeeInclusion.valueOf(value.trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("FEE_INCLUSION_INVALID", "费用口径只能是 INCLUDED、EXTRA 或 NOT_APPLICABLE");
        }
    }

    private BigDecimal scale2(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal scale4(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(4, RoundingMode.HALF_UP);
    }
}

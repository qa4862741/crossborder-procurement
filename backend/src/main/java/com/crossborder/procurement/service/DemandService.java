package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.DemandMessage;
import com.crossborder.procurement.domain.DemandVersion;
import com.crossborder.procurement.domain.GroupBuy;
import com.crossborder.procurement.domain.GroupParticipation;
import com.crossborder.procurement.domain.Quote;
import com.crossborder.procurement.domain.QuoteVersion;
import com.crossborder.procurement.domain.enums.AttachmentOwnerType;
import com.crossborder.procurement.domain.enums.DemandSource;
import com.crossborder.procurement.domain.enums.DemandStatus;
import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.MessageAuthorType;
import com.crossborder.procurement.domain.enums.NotificationType;
import com.crossborder.procurement.domain.enums.ParticipationStatus;
import com.crossborder.procurement.domain.enums.QuoteStatus;
import com.crossborder.procurement.domain.enums.QuoteVersionStatus;
import com.crossborder.procurement.repo.CustomerRepository;
import com.crossborder.procurement.repo.DemandMessageRepository;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.DemandVersionRepository;
import com.crossborder.procurement.repo.GroupBuyRepository;
import com.crossborder.procurement.repo.GroupParticipationRepository;
import com.crossborder.procurement.repo.QuoteAcceptanceRepository;
import com.crossborder.procurement.repo.QuoteRepository;
import com.crossborder.procurement.repo.QuoteVersionRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.web.dto.DemandDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DemandService {

    private final DemandRepository demandRepository;
    private final DemandVersionRepository versionRepository;
    private final DemandMessageRepository messageRepository;
    private final QuoteRepository quoteRepository;
    private final QuoteVersionRepository quoteVersionRepository;
    private final QuoteAcceptanceRepository acceptanceRepository;
    private final GroupParticipationRepository participationRepository;
    private final GroupBuyRepository groupBuyRepository;
    private final CustomerRepository customerRepository;
    private final DemandAssembler assembler;
    private final AttachmentService attachmentService;
    private final NumberGenerator numberGenerator;
    private final IdempotencyService idempotencyService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final AccessService accessService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<DemandDtos.Summary> listCustomer(AuthUser user, DemandStatus status, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), clamp(size));
        Page<Demand> result = status == null
                ? demandRepository.findByCustomerIdOrderByIdDesc(user.customerId(), pageable)
                : demandRepository.findByCustomerIdAndStatusOrderByIdDesc(user.customerId(), status, pageable);
        return PageResponse.of(result.map(assembler::summary));
    }

    @Transactional
    public DemandDtos.Detail create(AuthUser user, DemandDtos.CreateRequest request, String idempotencyKey) {
        return idempotencyService.execute("demand:create", idempotencyKey, request, DemandDtos.Detail.class,
                () -> doCreate(user, request));
    }

    private DemandDtos.Detail doCreate(AuthUser user, DemandDtos.CreateRequest request) {
        if (isBlank(request.description()) && (request.attachmentIds() == null || request.attachmentIds().isEmpty())) {
            throw ApiException.badRequest("DEMAND_CONTENT_REQUIRED", "请至少上传一张图片或填写文字说明");
        }
        Customer customer = customerRepository.findById(user.customerId())
                .orElseThrow(() -> ApiException.notFound("客户主体不存在"));
        Demand demand = new Demand();
        demand.setDemandNo(numberGenerator.next("DM"));
        demand.setCustomerId(user.customerId());
        demand.setSource(DemandSource.DIRECT);
        demand.setCurrentVersionNo(1);
        demand.setCreatedBy(user.id());
        demand.setStatus(DemandStatus.SUBMITTED);
        demand = demandRepository.save(demand);

        DemandVersion version = new DemandVersion();
        version.setDemandId(demand.getId());
        version.setVersionNo(1);
        applyVersion(version, request);
        version.setCreatedBy(user.id());
        versionRepository.save(version);

        if (request.attachmentIds() != null && !request.attachmentIds().isEmpty()) {
            attachmentService.bind(request.attachmentIds(), AttachmentOwnerType.DEMAND, demand.getId(), user);
        }
        if (!isQuotable(version)) {
            demand.setStatus(DemandStatus.NEED_INFO);
            demandRepository.save(demand);
        }
        auditService.log("DEMAND_CREATE", "DEMAND", demand.getId(), null, assembler.summary(demand),
                "demandNo=" + demand.getDemandNo());
        notificationService.notifyOperators(NotificationType.DEMAND_SUBMITTED,
                "新需求 " + demand.getDemandNo(),
                customer.getName() + " 提交了「" + version.getTitle() + "」",
                "DEMAND", demand.getId(), "/admin/demands/" + demand.getId());
        return assembler.detail(demand, user);
    }

    @Transactional(readOnly = true)
    public DemandDtos.Detail customerDetail(AuthUser user, Long id) {
        Demand demand = accessService.customerDemand(id, user);
        return assembler.detail(demand, user);
    }

    @Transactional
    public DemandDtos.Detail update(AuthUser user, Long id, DemandDtos.UpdateRequest request) {
        Demand demand = demandRepository.findByIdForUpdate(id)
                .orElseThrow(() -> ApiException.notFound("需求不存在或无权访问"));
        if (!demand.getCustomerId().equals(user.customerId())) {
            throw ApiException.notFound("需求不存在或无权访问");
        }
        List<GroupParticipation> participations = participationRepository.findByDemandIdOrderByIdDesc(id);
        boolean inGroup = participations.stream()
                .anyMatch(p -> p.getStatus() == ParticipationStatus.ACTIVE);
        if (inGroup) {
            throw ApiException.conflict("DEMAND_IN_GROUP",
                    "该需求已绑定拼单，请在拼单中修改数量，或先退出拼单");
        }
        if (acceptanceRepository.findByDemandId(id).isPresent()
                || demand.getStatus() == DemandStatus.INTENT_CONFIRMED
                || demand.getStatus() == DemandStatus.FOLLOW_UP) {
            throw ApiException.conflict("DEMAND_ACCEPTED",
                    "方案已接受，请通过变更申请调整，不能直接覆盖已确认的需求");
        }
        if (isTerminal(demand.getStatus())) {
            throw ApiException.conflict("DEMAND_CLOSED", "需求已结束，不能修改");
        }
        if (!demand.getCurrentVersionNo().equals(request.expectedVersionNo())) {
            throw ApiException.conflict("STALE_DEMAND_VERSION", "需求已被更新，请刷新后重试");
        }

        int nextVersion = demand.getCurrentVersionNo() + 1;
        DemandVersion version = new DemandVersion();
        version.setDemandId(id);
        version.setVersionNo(nextVersion);
        applyVersion(version, request);
        version.setCreatedBy(user.id());
        versionRepository.save(version);

        if (request.attachmentIds() != null && !request.attachmentIds().isEmpty()) {
            attachmentService.bind(request.attachmentIds(), AttachmentOwnerType.DEMAND, id, user);
        }

        boolean quoteWithdrawn = withdrawSentQuote(demand, "需求条件变化");
        demand.setCurrentVersionNo(nextVersion);
        demand.setStatus(isQuotable(version) ? DemandStatus.PROCESSING : DemandStatus.NEED_INFO);
        demandRepository.save(demand);

        auditService.log("DEMAND_UPDATE", "DEMAND", id, null, assembler.summary(demand),
                "version=" + nextVersion + (quoteWithdrawn ? ", quote withdrawn" : ""));
        notificationService.notifyOperators(NotificationType.DEMAND_UPDATED,
                "需求已更新 " + demand.getDemandNo(),
                "客户更新了需求条件，需重新复核" + (quoteWithdrawn ? "，旧报价已撤回" : ""),
                "DEMAND", id, "/admin/demands/" + id);
        return assembler.detail(demand, user);
    }

    @Transactional
    public DemandDtos.Detail supplement(AuthUser user, Long id, DemandDtos.MessageRequest request) {
        Demand demand = accessService.customerDemand(id, user);
        if (isTerminal(demand.getStatus())) {
            throw ApiException.conflict("DEMAND_CLOSED", "需求已结束，不能补充信息");
        }
        Customer customer = customerRepository.findById(user.customerId()).orElse(null);
        DemandMessage message = new DemandMessage();
        message.setDemandId(id);
        message.setAuthorType(MessageAuthorType.CUSTOMER);
        message.setAuthorId(user.id());
        message.setAuthorName(customer == null ? user.displayName() : customer.getName());
        message.setContent(request.content());
        message.setInternalOnly(false);
        messageRepository.save(message);

        DemandVersion current = versionRepository.findByDemandIdAndVersionNo(id, demand.getCurrentVersionNo())
                .orElse(null);
        if (demand.getStatus() == DemandStatus.NEED_INFO && current != null && isQuotable(current)) {
            demand.setStatus(DemandStatus.PROCESSING);
            demandRepository.save(demand);
        }
        auditService.log("DEMAND_SUPPLEMENT", "DEMAND", id, null, request.content());
        notificationService.notifyOperators(NotificationType.DEMAND_UPDATED,
                "需求补充 " + demand.getDemandNo(), request.content(),
                "DEMAND", id, "/admin/demands/" + id);
        return assembler.detail(demand, user);
    }

    @Transactional
    public DemandDtos.Detail cancel(AuthUser user, Long id, String reason) {
        Demand demand = demandRepository.findByIdForUpdate(id)
                .orElseThrow(() -> ApiException.notFound("需求不存在或无权访问"));
        if (!demand.getCustomerId().equals(user.customerId())) {
            throw ApiException.notFound("需求不存在或无权访问");
        }
        if (acceptanceRepository.findByDemandId(id).isPresent()) {
            throw ApiException.conflict("DEMAND_ACCEPTED",
                    "方案已接受，不能直接取消，请提交取消申请");
        }
        if (isTerminal(demand.getStatus())) {
            throw ApiException.conflict("DEMAND_CLOSED", "需求已结束");
        }
        List<GroupParticipation> participations = participationRepository.findByDemandIdOrderByIdDesc(id);
        for (GroupParticipation participation : participations) {
            if (participation.getStatus() != ParticipationStatus.ACTIVE) {
                continue;
            }
            GroupBuy group = groupBuyRepository.findById(participation.getGroupBuyId()).orElse(null);
            if (group != null && group.getStatus() == GroupBuyStatus.RECRUITING
                    && clock.instant().isBefore(group.getDeadlineAt())) {
                participation.setStatus(ParticipationStatus.WITHDRAWN);
                participation.setWithdrawnAt(clock.instant());
                participationRepository.save(participation);
            } else {
                throw ApiException.conflict("GROUP_LOCKED",
                        "需求已绑定拼单且已截止，只能提交变更或取消申请");
            }
        }
        withdrawSentQuote(demand, "需求取消");
        demand.setStatus(DemandStatus.CANCELLED);
        demandRepository.save(demand);
        auditService.log("DEMAND_CANCEL", "DEMAND", id, null, reason, "customer cancel");
        notificationService.notifyOperators(NotificationType.DEMAND_CANCELLED,
                "需求已取消 " + demand.getDemandNo(),
                reason == null ? "客户取消了需求" : reason,
                "DEMAND", id, "/admin/demands/" + id);
        return assembler.detail(demand, user);
    }

    @Transactional
    public DemandDtos.Detail requestInfo(AuthUser staff, Long id, String content) {
        Demand demand = accessService.staffDemand(id);
        if (isTerminal(demand.getStatus())) {
            throw ApiException.conflict("DEMAND_CLOSED", "需求已结束");
        }
        DemandMessage message = new DemandMessage();
        message.setDemandId(id);
        message.setAuthorType(MessageAuthorType.OPERATOR);
        message.setAuthorId(staff.id());
        message.setAuthorName(staff.displayName());
        message.setContent(content);
        message.setInternalOnly(false);
        messageRepository.save(message);
        demand.setStatus(DemandStatus.NEED_INFO);
        demandRepository.save(demand);
        auditService.log("DEMAND_REQUEST_INFO", "DEMAND", id, null, content);
        notificationService.notifyCustomer(demand.getCustomerId(), NotificationType.INFO_REQUIRED,
                "需求需要补充信息 " + demand.getDemandNo(), content,
                "DEMAND", id, "/demands/" + id);
        return assembler.detail(demand, staff);
    }

    @Transactional
    public DemandDtos.Detail addInternalNote(AuthUser staff, Long id, String content) {
        Demand demand = accessService.staffDemand(id);
        DemandMessage message = new DemandMessage();
        message.setDemandId(id);
        message.setAuthorType(MessageAuthorType.OPERATOR);
        message.setAuthorId(staff.id());
        message.setAuthorName(staff.displayName());
        message.setContent(content);
        message.setInternalOnly(true);
        messageRepository.save(message);
        auditService.log("DEMAND_INTERNAL_NOTE", "DEMAND", id, null, content);
        return assembler.detail(demand, staff);
    }

    private boolean withdrawSentQuote(Demand demand, String reason) {
        Quote quote = quoteRepository.findByDemandId(demand.getId()).orElse(null);
        if (quote == null || quote.getStatus() != QuoteStatus.SENT) {
            return false;
        }
        quote.setStatus(QuoteStatus.WITHDRAWN);
        quoteRepository.save(quote);
        if (quote.getCurrentVersionId() != null) {
            QuoteVersion version = quoteVersionRepository.findById(quote.getCurrentVersionId()).orElse(null);
            if (version != null && version.getStatus() == QuoteVersionStatus.SENT) {
                version.setStatus(QuoteVersionStatus.WITHDRAWN);
                version.setWithdrawReason(reason);
                quoteVersionRepository.save(version);
            }
        }
        notificationService.notifyCustomer(demand.getCustomerId(), NotificationType.QUOTE_WITHDRAWN,
                "报价已撤回 " + quote.getQuoteNo(), reason,
                "QUOTE", quote.getId(), "/quotes/" + quote.getId());
        return true;
    }

    private void applyVersion(DemandVersion version, DemandDtos.CreateRequest request) {
        version.setTitle(request.title().trim());
        String brand = emptyToNull(request.brand());
        version.setBrand(brand == null ? "No Brand" : brand);
        version.setDescription(request.description());
        version.setSpec(request.spec());
        version.setQuantity(request.quantity() == null ? BigDecimal.ZERO : request.quantity());
        version.setUnit(isBlank(request.unit()) ? "pcs" : request.unit().trim());
        version.setDestinationCountry(emptyToNull(request.destinationCountry()));
        version.setDestinationCity(emptyToNull(request.destinationCity()));
        version.setDestinationDetail(emptyToNull(request.destinationDetail()));
        version.setShippingMethod(emptyToNull(request.shippingMethod()));
    }

    private void applyVersion(DemandVersion version, DemandDtos.UpdateRequest request) {
        version.setTitle(request.title().trim());
        String brand = emptyToNull(request.brand());
        version.setBrand(brand == null ? "No Brand" : brand);
        version.setDescription(request.description());
        version.setSpec(request.spec());
        version.setQuantity(request.quantity() == null ? BigDecimal.ZERO : request.quantity());
        version.setUnit(isBlank(request.unit()) ? "pcs" : request.unit().trim());
        version.setDestinationCountry(emptyToNull(request.destinationCountry()));
        version.setDestinationCity(emptyToNull(request.destinationCity()));
        version.setDestinationDetail(emptyToNull(request.destinationDetail()));
        version.setShippingMethod(emptyToNull(request.shippingMethod()));
    }

    public boolean isQuotable(DemandVersion version) {
        return version != null
                && !isBlank(version.getSpec())
                && version.getQuantity() != null
                && version.getQuantity().compareTo(BigDecimal.ZERO) > 0
                && !isBlank(version.getUnit())
                && !isBlank(version.getDestinationCountry());
    }

    private boolean isTerminal(DemandStatus status) {
        return status == DemandStatus.CANCELLED || status == DemandStatus.COMPLETED
                || status == DemandStatus.CLOSED_LOST;
    }

    private int clamp(int size) {
        if (size <= 0) {
            return 20;
        }
        return Math.min(size, 100);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String emptyToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }
}

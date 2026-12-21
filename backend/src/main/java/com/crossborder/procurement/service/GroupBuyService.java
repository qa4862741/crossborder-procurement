package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.DemandVersion;
import com.crossborder.procurement.domain.FollowUpOrder;
import com.crossborder.procurement.domain.GroupBuy;
import com.crossborder.procurement.domain.GroupParticipation;
import com.crossborder.procurement.domain.Quote;
import com.crossborder.procurement.domain.QuoteVersion;
import com.crossborder.procurement.domain.enums.DemandSource;
import com.crossborder.procurement.domain.enums.DemandStatus;
import com.crossborder.procurement.domain.enums.FollowUpSource;
import com.crossborder.procurement.domain.enums.FollowUpStage;
import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.GroupResult;
import com.crossborder.procurement.domain.enums.GroupScope;
import com.crossborder.procurement.domain.enums.NotificationType;
import com.crossborder.procurement.domain.enums.ParticipationStatus;
import com.crossborder.procurement.domain.enums.QuoteStatus;
import com.crossborder.procurement.domain.enums.QuoteVersionStatus;
import com.crossborder.procurement.repo.CustomerRepository;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.DemandVersionRepository;
import com.crossborder.procurement.repo.FollowUpOrderRepository;
import com.crossborder.procurement.repo.GroupBuyRepository;
import com.crossborder.procurement.repo.GroupParticipationRepository;
import com.crossborder.procurement.repo.QuoteAcceptanceRepository;
import com.crossborder.procurement.repo.QuoteRepository;
import com.crossborder.procurement.repo.QuoteVersionRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.web.dto.GroupDtos;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class GroupBuyService {

    private static final List<GroupBuyStatus> CUSTOMER_VISIBLE = List.of(
            GroupBuyStatus.RECRUITING, GroupBuyStatus.CLOSED_PENDING_VERIFICATION,
            GroupBuyStatus.FORMED, GroupBuyStatus.FAILED, GroupBuyStatus.CANCELLED);

    private final GroupBuyRepository groupRepository;
    private final GroupParticipationRepository participationRepository;
    private final DemandRepository demandRepository;
    private final DemandVersionRepository demandVersionRepository;
    private final QuoteRepository quoteRepository;
    private final QuoteVersionRepository quoteVersionRepository;
    private final QuoteAcceptanceRepository acceptanceRepository;
    private final FollowUpOrderRepository followUpOrderRepository;
    private final CustomerRepository customerRepository;
    private final GroupAssembler assembler;
    private final AttachmentService attachmentService;
    private final NumberGenerator numberGenerator;
    private final SnapshotService snapshotService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final AccessService accessService;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<GroupDtos.Summary> customerList(AuthUser user, GroupBuyStatus status, GroupScope scope,
                                                        int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), clamp(size));
        List<GroupBuyStatus> statuses = status != null && CUSTOMER_VISIBLE.contains(status)
                ? List.of(status) : CUSTOMER_VISIBLE;
        Page<GroupBuy> result = scope == null
                ? groupRepository.findByStatusInOrderByIdDesc(statuses, pageable)
                : groupRepository.findByStatusInAndScopeOrderByIdDesc(statuses, scope, pageable);
        return PageResponse.of(result.map(group -> assembler.summary(group, user)));
    }

    @Transactional(readOnly = true)
    public GroupDtos.Detail customerDetail(AuthUser user, Long groupId) {
        return assembler.detail(accessService.customerGroup(groupId, user), user);
    }

    @Transactional(readOnly = true)
    public PageResponse<GroupDtos.Summary> adminList(GroupBuyStatus status, String q, GroupScope scope,
                                                     int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), clamp(size));
        Page<GroupBuy> result = groupRepository.search(status, scope, blankToNull(q), pageable);
        return PageResponse.of(result.map(group -> assembler.summary(group, null)));
    }

    @Transactional(readOnly = true)
    public GroupDtos.Detail adminDetail(Long groupId) {
        return assembler.detail(accessService.staffGroup(groupId), staffViewer());
    }

    @Transactional
    public GroupDtos.Detail createDraft(AuthUser staff, GroupDtos.SaveRequest request) {
        GroupBuy group = new GroupBuy();
        group.setGroupNo(numberGenerator.next("GRP"));
        group.setStatus(GroupBuyStatus.DRAFT);
        group.setCreatedBy(staff.id());
        group.setTermsVersion(1);
        apply(group, request);
        groupRepository.save(group);
        if (request.imageAttachmentId() != null) {
            attachmentService.bind(List.of(request.imageAttachmentId()),
                    com.crossborder.procurement.domain.enums.AttachmentOwnerType.GROUP_BUY,
                    group.getId(), staff);
        }
        auditService.log("GROUP_CREATE", "GROUP_BUY", group.getId(), null, assembler.summary(group, null));
        return assembler.detail(group, staffViewer());
    }

    @Transactional
    public GroupDtos.Detail updateDraft(AuthUser staff, Long groupId, GroupDtos.SaveRequest request) {
        GroupBuy group = groupRepository.findByIdForUpdate(groupId)
                .orElseThrow(() -> ApiException.notFound("拼单不存在"));
        if (group.getStatus() != GroupBuyStatus.DRAFT) {
            throw ApiException.conflict("GROUP_PUBLISHED",
                    "拼单已发布，条款不可覆盖；如需修改请关闭原团并新建");
        }
        apply(group, request);
        groupRepository.save(group);
        auditService.log("GROUP_UPDATE", "GROUP_BUY", groupId, null, assembler.summary(group, null));
        return assembler.detail(group, staffViewer());
    }

    @Transactional
    public GroupDtos.Detail publish(AuthUser staff, Long groupId) {
        GroupBuy group = groupRepository.findByIdForUpdate(groupId)
                .orElseThrow(() -> ApiException.notFound("拼单不存在"));
        if (group.getStatus() != GroupBuyStatus.DRAFT) {
            throw ApiException.conflict("GROUP_NOT_DRAFT", "只有草稿可以发布");
        }
        validateForPublish(group);
        group.setStatus(GroupBuyStatus.RECRUITING);
        group.setPublishedAt(clock.instant());
        group.setTermsVersion(group.getTermsVersion() == null ? 1 : group.getTermsVersion());
        groupRepository.save(group);
        auditService.log("GROUP_PUBLISH", "GROUP_BUY", groupId, null, assembler.summary(group, null));
        return assembler.detail(group, staffViewer());
    }

    @Transactional
    public GroupDtos.Detail cancel(AuthUser staff, Long groupId, String reason) {
        GroupBuy group = groupRepository.findByIdForUpdate(groupId)
                .orElseThrow(() -> ApiException.notFound("拼单不存在"));
        if (group.getStatus() != GroupBuyStatus.RECRUITING) {
            throw ApiException.conflict("GROUP_NOT_RECRUITING", "只有招募中的拼单可以取消");
        }
        group.setStatus(GroupBuyStatus.CANCELLED);
        group.setClosedAt(clock.instant());
        group.setResultReason(reason);
        groupRepository.save(group);
        List<GroupParticipation> participants = participationRepository
                .findByGroupBuyIdAndStatusOrderByIdAsc(groupId, ParticipationStatus.ACTIVE);
        for (GroupParticipation participation : participants) {
            participation.setStatus(ParticipationStatus.CANCELLED);
            participation.setWithdrawnAt(clock.instant());
            participationRepository.save(participation);
            Demand demand = demandRepository.findById(participation.getDemandId()).orElse(null);
            if (demand != null && !isTerminal(demand.getStatus())) {
                demand.setStatus(DemandStatus.PROCESSING);
                demandRepository.save(demand);
            }
            notificationService.notifyCustomer(participation.getCustomerId(), NotificationType.GROUP_RESULT,
                    "拼单已取消 " + group.getGroupNo(), reason,
                    "GROUP_BUY", groupId, "/group-buys/" + groupId);
        }
        auditService.log("GROUP_CANCEL", "GROUP_BUY", groupId, null, reason);
        return assembler.detail(group, staffViewer());
    }

    @Transactional
    public GroupDtos.Detail join(AuthUser user, Long groupId, GroupDtos.JoinRequest request, String idempotencyKey) {
        return idempotencyService.execute("group:join", idempotencyKey, request, GroupDtos.Detail.class,
                () -> doJoin(user, groupId, request));
    }

    private GroupDtos.Detail doJoin(AuthUser user, Long groupId, GroupDtos.JoinRequest request) {
        GroupBuy group = groupRepository.findByIdForUpdate(groupId)
                .orElseThrow(() -> ApiException.notFound("拼单不存在或无权访问"));
        requireRecruitingBeforeDeadline(group);
        validateQuantity(group, request.quantity());

        GroupParticipation existing = participationRepository
                .findByGroupAndCustomerForUpdate(groupId, user.customerId()).orElse(null);
        if (existing != null && existing.getStatus() == ParticipationStatus.ACTIVE) {
            throw ApiException.conflict("ALREADY_JOINED", "已参与该团，请直接修改数量");
        }
        if (existing != null && existing.getStatus() == ParticipationStatus.CANCELLED) {
            throw ApiException.conflict("GROUP_CANCELLED", "拼单已取消，不能参与");
        }
        Long boundDemandId = request.demandId() != null ? request.demandId()
                : existing == null ? null : existing.getDemandId();
        Demand demand = resolveDemand(user, group, boundDemandId, request.quantity(), existing == null);
        DemandVersion version = demandVersionRepository
                .findFirstByDemandIdOrderByVersionNoDesc(demand.getId())
                .orElseThrow(() -> ApiException.notFound("需求版本不存在"));

        GroupParticipation participation = existing == null ? new GroupParticipation() : existing;
        participation.setGroupBuyId(groupId);
        participation.setCustomerId(user.customerId());
        participation.setDemandId(demand.getId());
        participation.setDemandVersionId(version.getId());
        participation.setQuantity(request.quantity());
        participation.setTermsVersion(group.getTermsVersion());
        participation.setStatus(ParticipationStatus.ACTIVE);
        if (participation.getJoinedAt() == null) {
            participation.setJoinedAt(clock.instant());
        }
        participationRepository.save(participation);

        demand.setStatus(DemandStatus.GROUP_INTENT);
        demandRepository.save(demand);
        auditService.log("GROUP_JOIN", "GROUP_BUY", groupId, null,
                Map.of("quantity", request.quantity(), "demandId", demand.getId()),
                "customer=" + user.customerId());
        return assembler.detail(group, user);
    }

    @Transactional
    public GroupDtos.Detail updateParticipation(AuthUser user, Long groupId, Long participationId,
                                                GroupDtos.UpdateRequest request) {
        GroupBuy group = groupRepository.findByIdForUpdate(groupId)
                .orElseThrow(() -> ApiException.notFound("拼单不存在或无权访问"));
        GroupParticipation participation = participationRepository
                .findByGroupAndCustomerForUpdate(groupId, user.customerId())
                .orElseThrow(() -> ApiException.notFound("参与记录不存在或无权访问"));
        if (!participation.getId().equals(participationId)) {
            throw ApiException.notFound("参与记录不存在或无权访问");
        }
        requireRecruitingBeforeDeadline(group);
        if (participation.getStatus() != ParticipationStatus.ACTIVE) {
            throw ApiException.conflict("PARTICIPATION_NOT_ACTIVE", "当前参与记录已退出，不能修改");
        }
        if (request.expectedVersion() != null && participation.getRowVersion() != null
                && request.expectedVersion().longValue() != participation.getRowVersion()) {
            throw ApiException.conflict("STALE_PARTICIPATION", "参与记录已更新，请刷新后重试");
        }
        validateQuantity(group, request.quantity());

        Demand demand = demandRepository.findByIdForUpdate(participation.getDemandId())
                .orElseThrow(() -> ApiException.notFound("关联需求不存在"));
        if (acceptanceExists(demand.getId())) {
            throw ApiException.conflict("DEMAND_ACCEPTED", "需求已接受直接采购方案，不能修改拼单数量");
        }
        withdrawSentQuote(demand, "拼单数量变更");
        DemandVersion previous = demandVersionRepository
                .findFirstByDemandIdOrderByVersionNoDesc(demand.getId())
                .orElseThrow(() -> ApiException.notFound("需求版本不存在"));
        DemandVersion version = new DemandVersion();
        version.setDemandId(demand.getId());
        version.setVersionNo(demand.getCurrentVersionNo() + 1);
        version.setTitle(previous.getTitle());
        version.setDescription(previous.getDescription());
        version.setSpec(group.getSpec());
        version.setQuantity(request.quantity());
        version.setUnit(group.getUnit());
        version.setDestinationCountry(group.getDestinationCountry());
        version.setDestinationDetail(group.getDestinationDetail());
        version.setCreatedBy(user.id());
        demandVersionRepository.save(version);

        demand.setCurrentVersionNo(version.getVersionNo());
        demand.setStatus(DemandStatus.GROUP_INTENT);
        demandRepository.save(demand);

        participation.setDemandVersionId(version.getId());
        participation.setQuantity(request.quantity());
        participation.setTermsVersion(group.getTermsVersion());
        participationRepository.save(participation);
        auditService.log("GROUP_UPDATE_QUANTITY", "GROUP_BUY", groupId, null,
                Map.of("quantity", request.quantity(), "participation", participation.getId()));
        return assembler.detail(group, user);
    }

    @Transactional
    public GroupDtos.Detail withdraw(AuthUser user, Long groupId) {
        GroupBuy group = groupRepository.findByIdForUpdate(groupId)
                .orElseThrow(() -> ApiException.notFound("拼单不存在或无权访问"));
        GroupParticipation participation = participationRepository
                .findByGroupAndCustomerForUpdate(groupId, user.customerId())
                .orElseThrow(() -> ApiException.notFound("参与记录不存在或无权访问"));
        if (participation.getStatus() != ParticipationStatus.ACTIVE) {
            throw ApiException.conflict("PARTICIPATION_NOT_ACTIVE", "当前没有有效参与记录");
        }
        requireRecruitingBeforeDeadline(group);
        participation.setStatus(ParticipationStatus.WITHDRAWN);
        participation.setWithdrawnAt(clock.instant());
        participationRepository.save(participation);

        Demand demand = demandRepository.findByIdForUpdate(participation.getDemandId()).orElse(null);
        if (demand != null && demand.getStatus() == DemandStatus.GROUP_INTENT) {
            demand.setStatus(DemandStatus.PROCESSING);
            demandRepository.save(demand);
        }
        auditService.log("GROUP_WITHDRAW", "GROUP_BUY", groupId, null,
                Map.of("participation", participation.getId(), "quantity", participation.getQuantity()));
        return assembler.detail(group, user);
    }

    @Transactional
    public void closeIfDue(Long groupId) {
        GroupBuy group = groupRepository.findByIdForUpdate(groupId).orElse(null);
        if (group == null || group.getStatus() != GroupBuyStatus.RECRUITING) {
            return;
        }
        if (clock.instant().isBefore(group.getDeadlineAt())) {
            return;
        }
        freeze(group);
    }

    @Transactional
    public int closeDueGroups() {
        int closed = 0;
        for (GroupBuy group : groupRepository.findByStatusAndDeadlineAtLessThanEqual(
                GroupBuyStatus.RECRUITING, clock.instant())) {
            closeIfDue(group.getId());
            closed++;
        }
        return closed;
    }

    private void freeze(GroupBuy group) {
        List<GroupParticipation> active = participationRepository
                .findByGroupBuyIdAndStatusOrderByIdAsc(group.getId(), ParticipationStatus.ACTIVE);
        BigDecimal total = active.stream().map(GroupParticipation::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        group.setStatus(GroupBuyStatus.CLOSED_PENDING_VERIFICATION);
        group.setClosedAt(clock.instant());
        group.setFrozenTotalQty(total);
        group.setFrozenParticipantCount(active.size());
        group.setFrozenSnapshot(writeFrozenSnapshot(active));
        group.setMoqReached(total.compareTo(group.getMoq()) >= 0);
        group.setCurrentEffectiveQty(total);
        group.setProcurementPaused(false);
        group.setPauseReason(null);
        groupRepository.save(group);
        auditService.log("GROUP_CLOSE", "GROUP_BUY", group.getId(), null,
                Map.of("frozenTotal", total, "participants", active.size()),
                "deadline=" + group.getDeadlineAt());
        for (GroupParticipation participation : active) {
            notificationService.notifyCustomer(participation.getCustomerId(), NotificationType.GROUP_CLOSED,
                    "拼单已截止 " + group.getGroupNo(),
                    "已冻结参与数量 " + participation.getQuantity() + " " + group.getUnit()
                            + "，运营正在核实采购条件，结果稍后公布。",
                    "GROUP_BUY", group.getId(), "/group-buys/" + group.getId());
        }
        notificationService.notifyOperators(NotificationType.GROUP_CLOSED,
                "拼单截止待核实 " + group.getGroupNo(),
                "冻结总量 " + total + " / MOQ " + group.getMoq() + "，请核实并公布结果",
                "GROUP_BUY", group.getId(), "/admin/group-buys/" + group.getId());
    }

    @Transactional
    public GroupDtos.Detail result(AuthUser staff, Long groupId, boolean formed, String reason) {
        GroupBuy group = groupRepository.findByIdForUpdate(groupId)
                .orElseThrow(() -> ApiException.notFound("拼单不存在"));
        if (group.getStatus() != GroupBuyStatus.CLOSED_PENDING_VERIFICATION) {
            throw ApiException.conflict("GROUP_NOT_CLOSED", "只有截止待核实的拼单可以公布结果");
        }
        if (formed) {
            if (!Boolean.TRUE.equals(group.getMoqReached())) {
                throw ApiException.conflict("MOQ_NOT_REACHED", "冻结数量未达到 MOQ，不能按原条款成团");
            }
            if (group.isProcurementPaused()) {
                throw ApiException.conflict("PROCUREMENT_PAUSED", "拼单采购已暂停，需先处理有效量不足");
            }
        }
        group.setResult(formed ? GroupResult.FORMED.name() : GroupResult.FAILED.name());
        group.setStatus(formed ? GroupBuyStatus.FORMED : GroupBuyStatus.FAILED);
        group.setResultReason(reason);
        group.setClosedAt(group.getClosedAt() == null ? clock.instant() : group.getClosedAt());
        groupRepository.save(group);

        List<GroupParticipation> active = participationRepository
                .findByGroupBuyIdAndStatusOrderByIdAsc(groupId, ParticipationStatus.ACTIVE);
        for (GroupParticipation participation : active) {
            if (formed) {
                createFollowUp(group, participation);
            } else {
                participation.setStatus(ParticipationStatus.CLOSED);
                participationRepository.save(participation);
            }
            Demand demand = demandRepository.findById(participation.getDemandId()).orElse(null);
            if (demand != null) {
                demand.setStatus(formed ? DemandStatus.INTENT_CONFIRMED : DemandStatus.PROCESSING);
                demandRepository.save(demand);
            }
            notificationService.notifyCustomer(participation.getCustomerId(), NotificationType.GROUP_RESULT,
                    "拼单结果 " + group.getGroupNo(),
                    (formed ? "已成团：" : "未成团：") + reason
                            + (formed ? "。下一步将核实采购与交付条件，成团不代表已付款或已采购。" : ""),
                    "GROUP_BUY", groupId, "/group-buys/" + groupId);
        }
        auditService.log("GROUP_RESULT", "GROUP_BUY", groupId, null,
                Map.of("formed", formed, "reason", reason), "frozenTotal=" + group.getFrozenTotalQty());
        return assembler.detail(group, staffViewer());
    }

    private void createFollowUp(GroupBuy group, GroupParticipation participation) {
        if (followUpOrderRepository.findBySourceTypeAndSourceId(FollowUpSource.GROUP, participation.getId())
                .isPresent()) {
            return;
        }
        Demand demand = demandRepository.findById(participation.getDemandId())
                .orElseThrow(() -> ApiException.conflict("DEMAND_MISSING", "参与记录关联需求不存在"));
        DemandVersion version = demandVersionRepository.findById(participation.getDemandVersionId())
                .orElseThrow(() -> ApiException.conflict("DEMAND_VERSION_MISSING", "参与记录关联需求版本不存在"));
        Customer customer = customerRepository.findById(participation.getCustomerId())
                .orElseThrow(() -> ApiException.conflict("CUSTOMER_MISSING", "客户主体不存在"));
        String snapshot = snapshotService.groupSnapshot(group, participation, demand, version, customer);

        FollowUpOrder followUp = new FollowUpOrder();
        followUp.setOrderNo(numberGenerator.next("FU"));
        followUp.setCustomerId(participation.getCustomerId());
        followUp.setDemandId(demand.getId());
        followUp.setSourceType(FollowUpSource.GROUP);
        followUp.setSourceId(participation.getId());
        followUp.setGroupBuyId(group.getId());
        followUp.setSnapshotJson(snapshot);
        followUp.setStage(FollowUpStage.PENDING_VERIFICATION);
        followUpOrderRepository.save(followUp);
    }

    @Transactional
    public GroupDtos.Detail approveWithdrawal(AuthUser staff, Long groupId, Long participationId,
                                              BigDecimal requestedQuantity, String reason) {
        GroupBuy group = groupRepository.findByIdForUpdate(groupId)
                .orElseThrow(() -> ApiException.notFound("拼单不存在"));
        if (group.getStatus() == GroupBuyStatus.RECRUITING
                || group.getStatus() == GroupBuyStatus.DRAFT
                || group.getStatus() == GroupBuyStatus.CANCELLED) {
            throw ApiException.conflict("GROUP_NOT_FROZEN", "拼单尚未截止，不能登记截止后撤回");
        }
        GroupParticipation participation = participationRepository.findById(participationId)
                .orElseThrow(() -> ApiException.notFound("参与记录不存在"));
        if (!participation.getGroupBuyId().equals(groupId)) {
            throw ApiException.notFound("参与记录不属于该拼单");
        }
        if (participation.getStatus() != ParticipationStatus.ACTIVE) {
            throw ApiException.conflict("PARTICIPATION_NOT_ACTIVE", "只有有效参与记录可以登记撤回");
        }
        BigDecimal alreadyWithdrawn = participation.getWithdrawnQty() == null
                ? BigDecimal.ZERO : participation.getWithdrawnQty();
        BigDecimal remaining = participation.getQuantity().subtract(alreadyWithdrawn);
        BigDecimal withdraw = requestedQuantity == null ? remaining : requestedQuantity;
        if (withdraw.compareTo(BigDecimal.ZERO) <= 0 || withdraw.compareTo(remaining) > 0) {
            throw ApiException.badRequest("WITHDRAW_QUANTITY_INVALID",
                    "撤回数量必须大于 0 且不超过该客户当前有效数量 " + remaining + " " + group.getUnit());
        }
        if (withdraw.stripTrailingZeros().scale() > 0) {
            throw ApiException.badRequest("WITHDRAW_QUANTITY_NOT_INTEGER", "撤回数量必须为整数");
        }
        participation.setWithdrawnQty(alreadyWithdrawn.add(withdraw));
        if (participation.getWithdrawnQty().compareTo(participation.getQuantity()) >= 0) {
            participation.setStatus(ParticipationStatus.WITHDRAWN_AFTER_FREEZE);
            participation.setWithdrawnAt(clock.instant());
        }
        participationRepository.save(participation);
        recalculateEffective(group, reason);
        auditService.log("GROUP_POST_FREEZE_WITHDRAW", "GROUP_BUY", groupId, null,
                Map.of("participation", participationId, "quantity", withdraw, "reason", reason));
        return assembler.detail(group, staffViewer());
    }

    private void recalculateEffective(GroupBuy group, String reason) {
        BigDecimal withdrawn = participationRepository.findByGroupBuyIdOrderByIdAsc(group.getId()).stream()
                .map(item -> item.getWithdrawnQty() == null ? BigDecimal.ZERO : item.getWithdrawnQty())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal effective = group.getFrozenTotalQty() == null ? BigDecimal.ZERO
                : group.getFrozenTotalQty().subtract(withdrawn);
        group.setCurrentEffectiveQty(effective);
        if (effective.compareTo(group.getMoq()) < 0) {
            group.setProcurementPaused(true);
            group.setPauseReason("截止后获准撤回 " + withdrawn + " " + group.getUnit()
                    + "，当前有效拟采购量 " + effective + " 低于 MOQ " + group.getMoq()
                    + "，整批采购暂停，需人工核实");
            notificationService.notifyOperators(NotificationType.GROUP_SHORTFALL,
                    "拼单有效量不足 " + group.getGroupNo(), group.getPauseReason(),
                    "GROUP_BUY", group.getId(), "/admin/group-buys/" + group.getId());
        } else {
            group.setProcurementPaused(false);
            group.setPauseReason(null);
        }
        groupRepository.save(group);
    }

    private Demand resolveDemand(AuthUser user, GroupBuy group, Long demandId, BigDecimal quantity,
                                 boolean createNew) {
        if (demandId == null) {
            if (!createNew) {
                throw ApiException.conflict("DEMAND_REQUIRED", "参与记录缺少关联需求");
            }
            Demand demand = new Demand();
            demand.setDemandNo(numberGenerator.next("DM"));
            demand.setCustomerId(user.customerId());
            demand.setSource(DemandSource.GROUP);
            demand.setStatus(DemandStatus.GROUP_INTENT);
            demand.setCurrentVersionNo(1);
            demand.setCreatedBy(user.id());
            demand = demandRepository.save(demand);

            DemandVersion version = new DemandVersion();
            version.setDemandId(demand.getId());
            version.setVersionNo(1);
            version.setTitle(group.getProductName());
            version.setDescription("通过拼单登记自动创建");
            version.setSpec(group.getSpec());
            version.setQuantity(quantity);
            version.setUnit(group.getUnit());
            version.setDestinationCountry(group.getDestinationCountry());
            version.setDestinationDetail(group.getDestinationDetail());
            version.setCreatedBy(user.id());
            demandVersionRepository.save(version);
            return demand;
        }

        Demand demand = demandRepository.findByIdForUpdate(demandId)
                .orElseThrow(() -> ApiException.notFound("需求不存在或无权访问"));
        if (!demand.getCustomerId().equals(user.customerId())) {
            throw ApiException.notFound("需求不存在或无权访问");
        }
        if (acceptanceExists(demandId)) {
            throw ApiException.conflict("DEMAND_ACCEPTED", "需求已接受直接采购方案，不能以同一数量参加拼单");
        }
        if (isTerminal(demand.getStatus())) {
            throw ApiException.conflict("DEMAND_CLOSED", "需求已结束");
        }
        List<GroupParticipation> otherGroups = participationRepository.findByDemandIdOrderByIdDesc(demandId);
        boolean inAnotherGroup = otherGroups.stream()
                .anyMatch(item -> !item.getGroupBuyId().equals(group.getId())
                        && item.getStatus() == ParticipationStatus.ACTIVE);
        if (inAnotherGroup) {
            throw ApiException.conflict("DEMAND_IN_OTHER_GROUP", "该需求已参与其他拼单");
        }
        withdrawSentQuote(demand, "需求转入拼单");
        DemandVersion previous = demandVersionRepository.findFirstByDemandIdOrderByVersionNoDesc(demandId)
                .orElseThrow(() -> ApiException.notFound("需求版本不存在"));
        DemandVersion version = new DemandVersion();
        version.setDemandId(demandId);
        version.setVersionNo(demand.getCurrentVersionNo() + 1);
        version.setTitle(group.getProductName());
        version.setDescription(previous.getDescription());
        version.setSpec(group.getSpec());
        version.setQuantity(quantity);
        version.setUnit(group.getUnit());
        version.setDestinationCountry(group.getDestinationCountry());
        version.setDestinationDetail(group.getDestinationDetail());
        version.setCreatedBy(user.id());
        demandVersionRepository.save(version);
        demand.setCurrentVersionNo(version.getVersionNo());
        demand.setSource(DemandSource.GROUP);
        demand.setStatus(DemandStatus.GROUP_INTENT);
        demandRepository.save(demand);
        return demand;
    }

    private void withdrawSentQuote(Demand demand, String reason) {
        Quote quote = quoteRepository.findByDemandId(demand.getId()).orElse(null);
        if (quote == null || quote.getStatus() != QuoteStatus.SENT) {
            return;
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
                "QUOTE", quote.getId(), "/demands/" + demand.getId());
    }

    private void requireRecruitingBeforeDeadline(GroupBuy group) {
        if (group.getStatus() != GroupBuyStatus.RECRUITING) {
            throw ApiException.conflict("GROUP_NOT_RECRUITING",
                    "拼单当前状态为 " + group.getStatus().name() + "，不能参与或修改");
        }
        if (!clock.instant().isBefore(group.getDeadlineAt())) {
            throw ApiException.conflict("GROUP_DEADLINE_REACHED", "拼单已到截止时刻，不能参与、修改或退出");
        }
    }

    private void validateQuantity(GroupBuy group, BigDecimal quantity) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw ApiException.badRequest("QUANTITY_INVALID", "数量必须大于 0");
        }
        BigDecimal normalized = quantity.stripTrailingZeros();
        if (normalized.scale() > 0) {
            throw ApiException.badRequest("QUANTITY_NOT_INTEGER", "首版仅支持整数数量，单位为 " + group.getUnit());
        }
        if (quantity.compareTo(group.getMinParticipantQty()) < 0) {
            throw ApiException.badRequest("QUANTITY_BELOW_MIN",
                    "单客户最小参与量为 " + group.getMinParticipantQty() + " " + group.getUnit());
        }
        if (quantity.remainder(group.getStepQty()).compareTo(BigDecimal.ZERO) != 0) {
            throw ApiException.badRequest("QUANTITY_STEP_INVALID",
                    "数量必须是步长 " + group.getStepQty() + " " + group.getUnit() + " 的整数倍");
        }
    }

    private void validateForPublish(GroupBuy group) {
        if (!group.getDeadlineAt().isAfter(clock.instant())) {
            throw ApiException.unprocessable("DEADLINE_INVALID", "截止时间必须晚于当前时间");
        }
        for (Map.Entry<String, BigDecimal> entry : Map.of(
                "步长", group.getStepQty(),
                "MOQ", group.getMoq(),
                "最小参与量", group.getMinParticipantQty()).entrySet()) {
            BigDecimal value = entry.getValue();
            if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
                throw ApiException.unprocessable("GROUP_TERM_INVALID", entry.getKey() + "必须大于 0");
            }
            if (value.stripTrailingZeros().scale() > 0) {
                throw ApiException.unprocessable("GROUP_TERM_NOT_INTEGER", entry.getKey() + "必须为整数");
            }
        }
        if (group.getMoq().remainder(group.getStepQty()).compareTo(BigDecimal.ZERO) != 0
                || group.getMinParticipantQty().remainder(group.getStepQty()).compareTo(BigDecimal.ZERO) != 0) {
            throw ApiException.unprocessable("GROUP_STEP_MISMATCH", "MOQ 和最小参与量必须是步长的整数倍");
        }
        GroupScope scope = group.getScope() == null ? GroupScope.OVERSEAS : group.getScope();
        if (scope == GroupScope.DOMESTIC) {
            if (!"CN".equalsIgnoreCase(group.getDestinationCountry())
                    || group.getShippingFee() == null
                    || group.getShippingFee().compareTo(BigDecimal.ZERO) != 0) {
                throw ApiException.unprocessable("GROUP_DOMESTIC_TERMS_INVALID",
                        "国内拼单目的国必须为中国（CN）且免邮费");
            }
        } else if (group.getDestinationCountry() == null || group.getDestinationCountry().isBlank()) {
            throw ApiException.unprocessable("GROUP_DESTINATION_REQUIRED", "请填写目的国");
        }
    }

    private void apply(GroupBuy group, GroupDtos.SaveRequest request) {
        group.setTitle(request.title().trim());
        group.setSkuCode(request.skuCode());
        group.setProductName(request.productName().trim());
        group.setSpec(request.spec());
        group.setImageAttachmentId(request.imageAttachmentId());
        group.setUnit(request.unit().trim());
        group.setStepQty(request.stepQty());
        group.setMoq(request.moq());
        group.setMinParticipantQty(request.minParticipantQty());
        group.setPriceAmount(request.priceAmount().setScale(4, RoundingMode.HALF_UP));
        group.setCurrency(request.currency().trim().toUpperCase());
        group.setPriceTerms(request.priceTerms());
        GroupScope scope = request.scope() == null ? GroupScope.OVERSEAS : request.scope();
        group.setScope(scope);
        if (scope == GroupScope.DOMESTIC) {
            // Domestic (China) group buys always deliver inside China and never charge shipping.
            group.setDestinationCountry("CN");
            group.setDestinationDetail(null);
            group.setShippingFee(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        } else {
            String destinationCountry = request.destinationCountry() == null
                    ? null : request.destinationCountry().trim();
            if (destinationCountry == null || destinationCountry.isEmpty()) {
                throw ApiException.badRequest("DESTINATION_REQUIRED", "请填写目的国");
            }
            BigDecimal shippingFee = request.shippingFee() == null
                    ? BigDecimal.ZERO : request.shippingFee();
            if (shippingFee.compareTo(BigDecimal.ZERO) < 0) {
                throw ApiException.badRequest("SHIPPING_FEE_INVALID", "邮费不能为负数");
            }
            group.setDestinationCountry(destinationCountry);
            group.setDestinationDetail(request.destinationDetail());
            group.setShippingFee(shippingFee.setScale(2, RoundingMode.HALF_UP));
        }
        group.setDeadlineAt(request.deadlineAt());
        group.setDeadlineTimezone(request.deadlineTimezone());
        group.setExitRule(request.exitRule());
        group.setFailureRule(request.failureRule());
        group.setServiceTerms(request.serviceTerms());
    }

    private String writeFrozenSnapshot(List<GroupParticipation> active) {
        List<Map<String, Object>> snapshot = new ArrayList<>();
        for (GroupParticipation participation : active) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("participationId", participation.getId());
            item.put("customerId", participation.getCustomerId());
            item.put("demandId", participation.getDemandId());
            item.put("demandVersionId", participation.getDemandVersionId());
            item.put("quantity", participation.getQuantity());
            item.put("termsVersion", participation.getTermsVersion());
            item.put("joinedAt", participation.getJoinedAt());
            snapshot.add(item);
        }
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception ex) {
            throw new IllegalStateException("无法生成拼单冻结快照", ex);
        }
    }

    private boolean acceptanceExists(Long demandId) {
        return acceptanceRepository.findByDemandId(demandId).isPresent();
    }

    private boolean isTerminal(DemandStatus status) {
        return status == DemandStatus.CANCELLED || status == DemandStatus.COMPLETED
                || status == DemandStatus.CLOSED_LOST;
    }

    private AuthUser staffViewer() {
        return new AuthUser(0L, "system", "系统", com.crossborder.procurement.domain.enums.UserRole.ADMIN, null);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private int clamp(int size) {
        return size <= 0 ? 20 : Math.min(size, 100);
    }
}

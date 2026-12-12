package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.ExceptionCase;
import com.crossborder.procurement.domain.FollowUpOrder;
import com.crossborder.procurement.domain.GroupParticipation;
import com.crossborder.procurement.domain.enums.CustomerDecision;
import com.crossborder.procurement.domain.enums.DemandStatus;
import com.crossborder.procurement.domain.enums.ExceptionStatus;
import com.crossborder.procurement.domain.enums.ExceptionType;
import com.crossborder.procurement.domain.enums.FollowUpStage;
import com.crossborder.procurement.domain.enums.NotificationType;
import com.crossborder.procurement.domain.enums.ParticipationStatus;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.ExceptionCaseRepository;
import com.crossborder.procurement.repo.FollowUpOrderRepository;
import com.crossborder.procurement.repo.GroupParticipationRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.web.dto.OpsDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ExceptionService {

    private final ExceptionCaseRepository caseRepository;
    private final DemandRepository demandRepository;
    private final FollowUpOrderRepository followUpRepository;
    private final GroupParticipationRepository participationRepository;
    private final OpsAssembler assembler;
    private final NumberGenerator numberGenerator;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final AccessService accessService;
    private final Clock clock;

    @Transactional
    public OpsDtos.ExceptionView create(AuthUser user, OpsDtos.ExceptionCreateRequest request) {
        ExceptionType type = parseType(request.type());
        Long customerId;
        Long demandId = request.demandId();
        Long followUpId = request.followUpId();
        Long groupBuyId = request.groupBuyId();

        if (user.isCustomer()) {
            customerId = user.customerId();
            if (demandId != null) {
                accessService.customerDemand(demandId, user);
            }
            if (followUpId != null) {
                FollowUpOrder order = accessService.customerFollowUp(followUpId, user);
                demandId = demandId == null ? order.getDemandId() : demandId;
                groupBuyId = groupBuyId == null ? order.getGroupBuyId() : groupBuyId;
            }
            if (groupBuyId != null) {
                List<GroupParticipation> participations = participationRepository
                        .findByGroupBuyIdAndCustomerId(groupBuyId, user.customerId())
                        .map(List::of).orElse(List.of());
                if (participations.stream().noneMatch(p -> p.getStatus() == ParticipationStatus.ACTIVE
                        || p.getStatus() == ParticipationStatus.WITHDRAWN_AFTER_FREEZE
                        || p.getStatus() == ParticipationStatus.CLOSED)) {
                    throw ApiException.notFound("拼单参与记录不存在或无权访问");
                }
            }
            if (demandId == null && followUpId == null && groupBuyId == null) {
                throw ApiException.badRequest("EXCEPTION_LINK_REQUIRED", "请关联需求、跟进单或拼单");
            }
        } else {
            if (followUpId != null) {
                FollowUpOrder order = accessService.staffFollowUp(followUpId);
                customerId = order.getCustomerId();
                demandId = demandId == null ? order.getDemandId() : demandId;
                groupBuyId = groupBuyId == null ? order.getGroupBuyId() : groupBuyId;
            } else if (demandId != null) {
                Demand demand = accessService.staffDemand(demandId);
                customerId = demand.getCustomerId();
            } else {
                throw ApiException.badRequest("EXCEPTION_LINK_REQUIRED", "请关联需求或跟进单");
            }
        }

        ExceptionCase item = new ExceptionCase();
        item.setCaseNo(numberGenerator.next("EX"));
        item.setCustomerId(customerId);
        item.setDemandId(demandId);
        item.setFollowUpId(followUpId);
        item.setGroupBuyId(groupBuyId);
        item.setType(type);
        item.setDescription(request.description().trim());
        item.setStatus(ExceptionStatus.OPEN);
        item.setCustomerDecision(CustomerDecision.PENDING);
        if (!user.isCustomer()) {
            item.setOwnerId(user.id());
            item.setOwnerName(user.displayName());
        }
        caseRepository.save(item);
        auditService.log("EXCEPTION_CREATE", "EXCEPTION", item.getId(), null,
                java.util.Map.of("type", type.name(), "description", request.description()));
        if (user.isCustomer()) {
            notificationService.notifyOperators(NotificationType.EXCEPTION_CREATED,
                    "客户提交异常 " + item.getCaseNo(), request.description(),
                    "EXCEPTION", item.getId(), "/admin/exceptions/" + item.getId());
        } else {
            notificationService.notifyCustomer(customerId, NotificationType.EXCEPTION_CREATED,
                    "平台登记异常 " + item.getCaseNo(), request.description(),
                    "EXCEPTION", item.getId(), "/exceptions/" + item.getId());
        }
        return assembler.exceptionView(item, user);
    }

    @Transactional(readOnly = true)
    public PageResponse<OpsDtos.ExceptionView> listCustomer(AuthUser user, int page, int size) {
        Page<ExceptionCase> result = caseRepository.findByCustomerIdOrderByIdDesc(user.customerId(),
                PageRequest.of(Math.max(page, 0), clamp(size)));
        return PageResponse.of(result.map(item -> assembler.exceptionView(item, user)));
    }

    @Transactional(readOnly = true)
    public OpsDtos.ExceptionView customerDetail(AuthUser user, Long id) {
        return assembler.exceptionView(accessService.customerException(id, user), user);
    }

    @Transactional(readOnly = true)
    public PageResponse<OpsDtos.ExceptionView> adminList(ExceptionStatus status, ExceptionType type,
                                                         String q, int page, int size) {
        AuthUser staff = new AuthUser(0L, "system", "系统",
                com.crossborder.procurement.domain.enums.UserRole.ADMIN, null);
        Page<ExceptionCase> result = caseRepository.search(status, type, blankToNull(q),
                PageRequest.of(Math.max(page, 0), clamp(size)));
        return PageResponse.of(result.map(item -> assembler.exceptionView(item, staff)));
    }

    @Transactional(readOnly = true)
    public OpsDtos.ExceptionView adminDetail(AuthUser staff, Long id) {
        return assembler.exceptionView(accessService.staffException(id), staff);
    }

    @Transactional
    public OpsDtos.ExceptionView feedback(AuthUser user, Long id, OpsDtos.ExceptionFeedbackRequest request) {
        ExceptionCase item = accessService.customerException(id, user);
        if (item.getStatus() == ExceptionStatus.RESOLVED) {
            throw ApiException.conflict("EXCEPTION_RESOLVED", "异常已结束");
        }
        CustomerDecision decision;
        try {
            decision = CustomerDecision.valueOf(request.decision().trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("DECISION_INVALID", "只能选择 ACCEPTED 或 REJECTED");
        }
        if (decision == CustomerDecision.PENDING) {
            throw ApiException.badRequest("DECISION_INVALID", "请选择接受或拒绝");
        }
        item.setCustomerDecision(decision);
        item.setCustomerFeedback(request.feedback());
        item.setStatus(ExceptionStatus.IN_PROGRESS);
        caseRepository.save(item);
        auditService.log("EXCEPTION_FEEDBACK", "EXCEPTION", id, null,
                java.util.Map.of("decision", decision.name(), "feedback", String.valueOf(request.feedback())));
        notificationService.notifyOperators(NotificationType.EXCEPTION_UPDATED,
                "客户反馈异常 " + item.getCaseNo(),
                (decision == CustomerDecision.ACCEPTED ? "客户接受方案" : "客户拒绝方案")
                        + (request.feedback() == null ? "" : "：" + request.feedback()),
                "EXCEPTION", id, "/admin/exceptions/" + id);
        return assembler.exceptionView(item, user);
    }

    @Transactional
    public OpsDtos.ExceptionView resolve(AuthUser staff, Long id, OpsDtos.ExceptionResolveRequest request) {
        ExceptionCase item = accessService.staffException(id);
        if (item.getStatus() == ExceptionStatus.RESOLVED) {
            throw ApiException.conflict("EXCEPTION_RESOLVED", "异常已结束");
        }
        item.setProposedSolution(request.solution());
        item.setResolution(request.resolution());
        item.setSolutionChangedTerms(request.changedTerms());
        item.setOwnerId(staff.id());
        item.setOwnerName(staff.displayName());
        ExceptionStatus target = parseStatus(request.status());
        item.setStatus(target);
        if (target == ExceptionStatus.RESOLVED) {
            item.setResolvedAt(clock.instant());
            handleCancellationResolution(item, staff, request.resolution());
        }
        caseRepository.save(item);
        auditService.log("EXCEPTION_RESOLVE", "EXCEPTION", id, null,
                java.util.Map.of("status", target.name(), "solution", String.valueOf(request.solution()),
                        "changedTerms", request.changedTerms()));
        notificationService.notifyCustomer(item.getCustomerId(), NotificationType.EXCEPTION_UPDATED,
                "异常处理更新 " + item.getCaseNo(),
                request.solution() == null ? request.resolution() : request.solution(),
                "EXCEPTION", id, "/exceptions/" + id);
        return assembler.exceptionView(item, staff);
    }

    private void handleCancellationResolution(ExceptionCase item, AuthUser staff, String resolution) {
        if (item.getType() != ExceptionType.CANCELLATION || item.getFollowUpId() == null) {
            return;
        }
        if (item.getCustomerDecision() == CustomerDecision.REJECTED) {
            return;
        }
        FollowUpOrder order = followUpRepository.findById(item.getFollowUpId()).orElse(null);
        if (order == null || order.getShippedAt() != null) {
            return;
        }
        if (order.getStage() == FollowUpStage.CANCELLED || order.getStage() == FollowUpStage.CLOSED) {
            return;
        }
        order.setStage(FollowUpStage.CANCELLED);
        order.setCancelledAt(clock.instant());
        order.setCancelReason(resolution == null ? "取消申请获准" : resolution);
        followUpRepository.save(order);
        Demand demand = demandRepository.findById(order.getDemandId()).orElse(null);
        if (demand != null) {
            demand.setStatus(DemandStatus.CANCELLED);
            demandRepository.save(demand);
        }
        auditService.log("FOLLOW_UP_CANCEL_FROM_EXCEPTION", "FOLLOW_UP", order.getId(), null,
                resolution == null ? "取消申请获准" : resolution);
    }

    private ExceptionType parseType(String value) {
        try {
            return ExceptionType.valueOf(value.trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("EXCEPTION_TYPE_INVALID", "异常类型不合法");
        }
    }

    private ExceptionStatus parseStatus(String value) {
        if (value == null || value.isBlank()) {
            return ExceptionStatus.IN_PROGRESS;
        }
        try {
            ExceptionStatus status = ExceptionStatus.valueOf(value.trim().toUpperCase());
            if (status == ExceptionStatus.OPEN) {
                return ExceptionStatus.IN_PROGRESS;
            }
            return status;
        } catch (Exception ex) {
            throw ApiException.badRequest("EXCEPTION_STATUS_INVALID", "异常状态不合法");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private int clamp(int size) {
        return size <= 0 ? 20 : Math.min(size, 100);
    }
}

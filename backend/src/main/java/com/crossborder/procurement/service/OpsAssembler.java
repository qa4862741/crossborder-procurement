package com.crossborder.procurement.service;

import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.ExceptionCase;
import com.crossborder.procurement.domain.FollowUpEvent;
import com.crossborder.procurement.domain.FollowUpOrder;
import com.crossborder.procurement.domain.GroupBuy;
import com.crossborder.procurement.domain.enums.CustomerDecision;
import com.crossborder.procurement.domain.enums.ExceptionStatus;
import com.crossborder.procurement.domain.enums.FollowUpStage;
import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.QcResult;
import com.crossborder.procurement.repo.CustomerRepository;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.ExceptionCaseRepository;
import com.crossborder.procurement.repo.FollowUpEventRepository;
import com.crossborder.procurement.repo.GroupBuyRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.web.dto.OpsDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OpsAssembler {

    private final CustomerRepository customerRepository;
    private final DemandRepository demandRepository;
    private final GroupBuyRepository groupBuyRepository;
    private final FollowUpEventRepository eventRepository;
    private final ExceptionCaseRepository exceptionRepository;
    private final AttachmentService attachmentService;
    private final SnapshotService snapshotService;
    private final SettingService settingService;

    public OpsDtos.FollowUpSummary summary(FollowUpOrder order) {
        Map<String, Object> snapshot = snapshotService.read(order.getSnapshotJson());
        Customer customer = customerRepository.findById(order.getCustomerId()).orElse(null);
        Demand demand = demandRepository.findById(order.getDemandId()).orElse(null);
        BigDecimal amount = snapshotService.decimal(snapshot, "totalAmount");
        if (amount == null) {
            BigDecimal unitPrice = snapshotService.decimal(snapshot, "priceAmount");
            BigDecimal quantity = snapshotService.decimal(snapshot, "quantity");
            if (unitPrice != null && quantity != null) {
                amount = unitPrice.multiply(quantity);
            }
        }
        return new OpsDtos.FollowUpSummary(
                order.getId(), order.getOrderNo(), order.getCustomerId(),
                customer == null ? null : customer.getName(),
                order.getDemandId(), demand == null ? null : demand.getDemandNo(),
                order.getSourceType().name(), order.getStage().name(),
                snapshotService.text(snapshot, "productName"),
                snapshotService.decimal(snapshot, "quantity"),
                snapshotService.text(snapshot, "unit"),
                amount, snapshotService.text(snapshot, "currency"),
                order.getUpdatedAt(),
                order.getQcResult() == QcResult.FAIL,
                procurementBlocked(order));
    }

    public OpsDtos.FollowUpDetail detail(FollowUpOrder order, AuthUser viewer) {
        Map<String, Object> snapshot = snapshotService.read(order.getSnapshotJson());
        Customer customer = customerRepository.findById(order.getCustomerId()).orElse(null);
        Demand demand = demandRepository.findById(order.getDemandId()).orElse(null);
        GroupBuy group = order.getGroupBuyId() == null ? null
                : groupBuyRepository.findById(order.getGroupBuyId()).orElse(null);
        List<OpsDtos.FollowUpEventView> events = eventRepository
                .findByFollowUpIdOrderByCreatedAtAscIdAsc(order.getId()).stream()
                .map(this::eventView).toList();
        List<OpsDtos.ExceptionView> exceptions = exceptionRepository
                .findByFollowUpIdOrderByIdDesc(order.getId()).stream()
                .map(item -> exceptionView(item, viewer)).toList();
        String qcImage = order.getQcAttachmentId() == null ? null
                : attachmentService.publicUrl(order.getQcAttachmentId());
        return new OpsDtos.FollowUpDetail(
                order.getId(), order.getOrderNo(), order.getCustomerId(),
                customer == null ? null : customer.getName(),
                order.getDemandId(), demand == null ? null : demand.getDemandNo(),
                order.getSourceType().name(), order.getGroupBuyId(),
                group == null ? null : group.getGroupNo(), order.getStage().name(),
                snapshotService.text(snapshot, "productName"), snapshotService.text(snapshot, "spec"),
                snapshotService.decimal(snapshot, "quantity"), snapshotService.text(snapshot, "unit"),
                snapshotService.decimal(snapshot, "totalAmount"), snapshotService.text(snapshot, "currency"),
                order.getSnapshotJson(), order.isProcurementPolicyOk(), order.isPaymentVerified(),
                order.isGoodsLocked(), order.isProcurementReleased(), order.getQcResult() == null ? null
                : order.getQcResult().name(),
                order.getQcCheckedAt(), order.getQcNote(), qcImage, order.getCarrier(), order.getTrackingNo(),
                order.getShippedAt(), order.getDeliveryNote(), order.getDeliveredAt(), order.getClosedAt(),
                order.getCancelReason(), order.getCreatedAt(), order.getUpdatedAt(), events, exceptions,
                allowedActions(order, viewer, group), customer == null ? null : customer.getTimezone());
    }

    public OpsDtos.ExceptionView exceptionView(ExceptionCase item, AuthUser viewer) {
        Customer customer = customerRepository.findById(item.getCustomerId()).orElse(null);
        Demand demand = item.getDemandId() == null ? null
                : demandRepository.findById(item.getDemandId()).orElse(null);
        List<String> actions = new ArrayList<>();
        if (viewer.isCustomer() && item.getStatus() != ExceptionStatus.RESOLVED
                && item.getProposedSolution() != null
                && item.getCustomerDecision() != CustomerDecision.ACCEPTED
                && item.getCustomerDecision() != CustomerDecision.REJECTED) {
            actions.add("ACCEPT_SOLUTION");
            actions.add("REJECT_SOLUTION");
        }
        if (viewer.isStaff() && item.getStatus() != ExceptionStatus.RESOLVED) {
            actions.add("PROPOSE_SOLUTION");
            actions.add("RESOLVE");
        }
        return new OpsDtos.ExceptionView(item.getId(), item.getCaseNo(), item.getCustomerId(),
                customer == null ? null : customer.getName(), item.getDemandId(),
                demand == null ? null : demand.getDemandNo(), item.getFollowUpId(), item.getGroupBuyId(),
                item.getType().name(), item.getDescription(), item.getStatus().name(),
                item.getProposedSolution(), item.isSolutionChangedTerms(), item.getCustomerFeedback(),
                item.getCustomerDecision() == null ? null : item.getCustomerDecision().name(),
                item.getOwnerName(), item.getResolution(), item.getResolvedAt(), item.getCreatedAt(),
                item.getUpdatedAt(), actions);
    }

    public OpsDtos.NotificationView notificationView(com.crossborder.procurement.domain.Notification item) {
        return new OpsDtos.NotificationView(item.getId(), item.getType().name(), item.getTitle(),
                item.getBody(), item.getBizType(), item.getBizId(), item.getActionPath(),
                item.getReadAt() != null, item.getCreatedAt());
    }

    public OpsDtos.AuditView auditView(com.crossborder.procurement.domain.AuditLog item) {
        return new OpsDtos.AuditView(item.getId(), item.getActorName(), item.getAction(),
                item.getObjectType(), item.getObjectId(), item.getBeforeJson(), item.getAfterJson(),
                item.getExtra(), item.getIp(), item.getCreatedAt());
    }

    private OpsDtos.FollowUpEventView eventView(FollowUpEvent event) {
        return new OpsDtos.FollowUpEventView(event.getId(), event.getAction(),
                event.getFromStage() == null ? null : event.getFromStage().name(),
                event.getToStage() == null ? null : event.getToStage().name(),
                event.getNote(), event.getOperatorName(), event.getCreatedAt());
    }

    private List<String> allowedActions(FollowUpOrder order, AuthUser viewer, GroupBuy group) {
        List<String> actions = new ArrayList<>();
        FollowUpStage stage = order.getStage();
        boolean terminal = stage == FollowUpStage.CLOSED || stage == FollowUpStage.CANCELLED;
        if (terminal) {
            return actions;
        }
        actions.add("ADD_EXCEPTION");
        if (viewer.isStaff()) {
            switch (stage) {
                case PENDING_VERIFICATION -> {
                    actions.add("EDIT_RELEASE");
                    if (canStartProcurement(order, group)) {
                        actions.add("START_PROCUREMENT");
                    }
                }
                case PROCUREMENT -> actions.add("RECORD_QC");
                case QC -> {
                    if (order.getQcResult() == QcResult.PASS) {
                        actions.add("SHIP");
                    }
                }
                case SHIPPING -> actions.add("DELIVER");
                case DELIVERED -> actions.add("CLOSE");
                default -> {
                }
            }
            actions.add("CANCEL");
        } else {
            actions.add("REQUEST_CHANGE");
            if (order.getQcResult() == QcResult.FAIL) {
                actions.add("VIEW_EXCEPTION");
            }
        }
        return actions;
    }

    public boolean procurementBlocked(FollowUpOrder order) {
        if (!order.isPaymentVerified() || !order.isGoodsLocked() || !order.isProcurementReleased()) {
            return true;
        }
        if (order.getGroupBuyId() == null) {
            return false;
        }
        GroupBuy group = groupBuyRepository.findById(order.getGroupBuyId()).orElse(null);
        return group == null || group.getStatus() != GroupBuyStatus.FORMED
                || group.isProcurementPaused()
                || (group.getCurrentEffectiveQty() != null && group.getCurrentEffectiveQty()
                .compareTo(group.getMoq()) < 0);
    }

    public boolean canStartProcurement(FollowUpOrder order, GroupBuy group) {
        if (!settingService.getBoolean(SettingService.PROCUREMENT_POLICY_CONFIGURED)) {
            return false;
        }
        return !procurementBlocked(order);
    }
}

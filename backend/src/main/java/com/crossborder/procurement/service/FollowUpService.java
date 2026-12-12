package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.ExceptionCase;
import com.crossborder.procurement.domain.FollowUpEvent;
import com.crossborder.procurement.domain.FollowUpOrder;
import com.crossborder.procurement.domain.GroupBuy;
import com.crossborder.procurement.domain.enums.DemandStatus;
import com.crossborder.procurement.domain.enums.ExceptionStatus;
import com.crossborder.procurement.domain.enums.ExceptionType;
import com.crossborder.procurement.domain.enums.FollowUpStage;
import com.crossborder.procurement.domain.enums.NotificationType;
import com.crossborder.procurement.domain.enums.QcResult;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.ExceptionCaseRepository;
import com.crossborder.procurement.repo.FollowUpEventRepository;
import com.crossborder.procurement.repo.FollowUpOrderRepository;
import com.crossborder.procurement.repo.GroupBuyRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.web.dto.OpsDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
public class FollowUpService {

    private final FollowUpOrderRepository orderRepository;
    private final FollowUpEventRepository eventRepository;
    private final ExceptionCaseRepository exceptionRepository;
    private final DemandRepository demandRepository;
    private final GroupBuyRepository groupBuyRepository;
    private final OpsAssembler assembler;
    private final SettingService settingService;
    private final NumberGenerator numberGenerator;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final AttachmentService attachmentService;
    private final AccessService accessService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<OpsDtos.FollowUpSummary> listCustomer(AuthUser user, int page, int size) {
        Page<FollowUpOrder> orders = orderRepository.findByCustomerIdOrderByIdDesc(user.customerId(),
                PageRequest.of(Math.max(page, 0), clamp(size)));
        return PageResponse.of(orders.map(assembler::summary));
    }

    @Transactional(readOnly = true)
    public OpsDtos.FollowUpDetail customerDetail(AuthUser user, Long id) {
        return assembler.detail(accessService.customerFollowUp(id, user), user);
    }

    @Transactional(readOnly = true)
    public PageResponse<OpsDtos.FollowUpSummary> adminList(FollowUpStage stage, String q, int page, int size) {
        Page<FollowUpOrder> orders = orderRepository.search(stage, blankToNull(q),
                PageRequest.of(Math.max(page, 0), clamp(size)));
        return PageResponse.of(orders.map(assembler::summary));
    }

    @Transactional(readOnly = true)
    public OpsDtos.FollowUpDetail adminDetail(AuthUser staff, Long id) {
        return assembler.detail(accessService.staffFollowUp(id), staff);
    }

    @Transactional
    public OpsDtos.FollowUpDetail release(AuthUser staff, Long id, OpsDtos.ReleaseRequest request) {
        FollowUpOrder order = accessService.staffFollowUp(id);
        requireStage(order, FollowUpStage.PENDING_VERIFICATION);
        order.setPaymentVerified(request.paymentVerified());
        order.setGoodsLocked(request.goodsLocked());
        order.setProcurementReleased(request.procurementReleased());
        orderRepository.save(order);
        addEvent(order, "UPDATE_RELEASE", FollowUpStage.PENDING_VERIFICATION, FollowUpStage.PENDING_VERIFICATION,
                request.note(), staff);
        auditService.log("FOLLOW_UP_RELEASE_UPDATE", "FOLLOW_UP", id, null,
                java.util.Map.of("paymentVerified", request.paymentVerified(),
                        "goodsLocked", request.goodsLocked(),
                        "procurementReleased", request.procurementReleased()));
        return assembler.detail(order, staff);
    }

    @Transactional
    public OpsDtos.FollowUpDetail startProcurement(AuthUser staff, Long id, String note) {
        FollowUpOrder order = accessService.staffFollowUp(id);
        requireStage(order, FollowUpStage.PENDING_VERIFICATION);
        if (!settingService.getBoolean(SettingService.PROCUREMENT_POLICY_CONFIGURED)) {
            throw ApiException.unprocessable("PROCUREMENT_POLICY_NOT_CONFIGURED",
                    "采购政策尚未配置，不能标记已采购；请先在系统设置中确认 D05/D06 条件");
        }
        if (!order.isPaymentVerified() || !order.isGoodsLocked() || !order.isProcurementReleased()) {
            throw ApiException.unprocessable("PROCUREMENT_CONDITIONS_UNMET",
                    "核款、锁货或采购放行条件未满足，不能进入采购处理中");
        }
        if (order.getGroupBuyId() != null) {
            GroupBuy group = groupBuyRepository.findById(order.getGroupBuyId())
                    .orElseThrow(() -> ApiException.notFound("拼单不存在"));
            if (group.getStatus() != com.crossborder.procurement.domain.enums.GroupBuyStatus.FORMED) {
                throw ApiException.unprocessable("GROUP_NOT_FORMED", "关联拼单未成团，不能进入采购");
            }
            if (group.isProcurementPaused()) {
                throw ApiException.unprocessable("GROUP_PAUSED", group.getPauseReason());
            }
            if (group.getCurrentEffectiveQty() != null
                    && group.getCurrentEffectiveQty().compareTo(group.getMoq()) < 0) {
                throw ApiException.unprocessable("GROUP_BELOW_MOQ",
                        "当前有效拟采购量低于 MOQ，整批采购暂停");
            }
        }
        order.setProcurementPolicyOk(true);
        transition(order, FollowUpStage.PROCUREMENT, "START_PROCUREMENT", note, staff);
        return assembler.detail(order, staff);
    }

    @Transactional
    public OpsDtos.FollowUpDetail recordQc(AuthUser staff, Long id, OpsDtos.QcRequest request) {
        FollowUpOrder order = accessService.staffFollowUp(id);
        if (order.getStage() != FollowUpStage.PROCUREMENT && order.getStage() != FollowUpStage.QC) {
            throw ApiException.conflict("QC_STAGE_INVALID", "只有采购处理中可以录入品控结果");
        }
        QcResult result;
        try {
            result = QcResult.valueOf(request.result().trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("QC_RESULT_INVALID", "品控结论只能是 PASS 或 FAIL");
        }
        order.setQcResult(result);
        order.setQcCheckedAt(clock.instant());
        order.setQcNote(request.note());
        order.setQcAttachmentId(request.attachmentId());
        order.setStage(FollowUpStage.QC);
        orderRepository.save(order);
        addEvent(order, "RECORD_QC", FollowUpStage.PROCUREMENT, FollowUpStage.QC,
                (result == QcResult.PASS ? "品控合格：" : "品控不合格：") + safe(request.note()), staff);
        auditService.log("FOLLOW_UP_QC", "FOLLOW_UP", id, null,
                java.util.Map.of("result", result.name(), "note", safe(request.note())));
        if (result == QcResult.FAIL) {
            createQualityException(order, request.note(), staff);
            notificationService.notifyCustomer(order.getCustomerId(), NotificationType.EXCEPTION_CREATED,
                    "品控发现问题 " + order.getOrderNo(),
                    "品控结论为不合格，运营将给出处理方案。发运已暂停。",
                    "FOLLOW_UP", id, "/follow-ups/" + id);
        } else {
            notificationService.notifyCustomer(order.getCustomerId(), NotificationType.FOLLOW_UP_UPDATED,
                    "品控合格 " + order.getOrderNo(), "商品品控已通过，等待发运安排。",
                    "FOLLOW_UP", id, "/follow-ups/" + id);
        }
        return assembler.detail(order, staff);
    }

    @Transactional
    public OpsDtos.FollowUpDetail ship(AuthUser staff, Long id, OpsDtos.ShipRequest request) {
        FollowUpOrder order = accessService.staffFollowUp(id);
        if (order.getStage() != FollowUpStage.QC) {
            throw ApiException.conflict("SHIP_STAGE_INVALID", "只有品控处理中可以发运");
        }
        if (order.getQcResult() != QcResult.PASS) {
            throw ApiException.unprocessable("QC_NOT_PASSED", "品控未通过，禁止按正常流程发运");
        }
        order.setCarrier(request.carrier().trim());
        order.setTrackingNo(request.trackingNo().trim());
        order.setShippedAt(request.shippedAt() == null ? clock.instant() : request.shippedAt());
        order.setStage(FollowUpStage.SHIPPING);
        orderRepository.save(order);
        addEvent(order, "SHIP", FollowUpStage.QC, FollowUpStage.SHIPPING, request.note(), staff);
        auditService.log("FOLLOW_UP_SHIP", "FOLLOW_UP", id, null,
                java.util.Map.of("carrier", request.carrier(), "trackingNo", request.trackingNo()));
        notificationService.notifyCustomer(order.getCustomerId(), NotificationType.FOLLOW_UP_UPDATED,
                "已发运 " + order.getOrderNo(),
                "物流方式：" + request.carrier() + "，运单号：" + request.trackingNo()
                        + "。该信息由运营于 " + clock.instant() + " 更新，非承运商实时轨迹。",
                "FOLLOW_UP", id, "/follow-ups/" + id);
        return assembler.detail(order, staff);
    }

    @Transactional
    public OpsDtos.FollowUpDetail deliver(AuthUser staff, Long id, String note) {
        FollowUpOrder order = accessService.staffFollowUp(id);
        requireStage(order, FollowUpStage.SHIPPING);
        order.setDeliveredAt(clock.instant());
        order.setDeliveryNote(note);
        order.setStage(FollowUpStage.DELIVERED);
        orderRepository.save(order);
        addEvent(order, "DELIVER", FollowUpStage.SHIPPING, FollowUpStage.DELIVERED, note, staff);
        auditService.log("FOLLOW_UP_DELIVER", "FOLLOW_UP", id, null, note);
        notificationService.notifyCustomer(order.getCustomerId(), NotificationType.FOLLOW_UP_UPDATED,
                "已交付 " + order.getOrderNo(), "运营已记录交付，请核对。",
                "FOLLOW_UP", id, "/follow-ups/" + id);
        return assembler.detail(order, staff);
    }

    @Transactional
    public OpsDtos.FollowUpDetail close(AuthUser staff, Long id, String note) {
        FollowUpOrder order = accessService.staffFollowUp(id);
        requireStage(order, FollowUpStage.DELIVERED);
        order.setClosedAt(clock.instant());
        order.setStage(FollowUpStage.CLOSED);
        orderRepository.save(order);
        Demand demand = demandRepository.findById(order.getDemandId()).orElse(null);
        if (demand != null) {
            demand.setStatus(DemandStatus.COMPLETED);
            demandRepository.save(demand);
        }
        addEvent(order, "CLOSE", FollowUpStage.DELIVERED, FollowUpStage.CLOSED, note, staff);
        auditService.log("FOLLOW_UP_CLOSE", "FOLLOW_UP", id, null, note);
        notificationService.notifyCustomer(order.getCustomerId(), NotificationType.FOLLOW_UP_UPDATED,
                "订单已关闭 " + order.getOrderNo(), note == null ? "交付完成，订单已关闭。" : note,
                "FOLLOW_UP", id, "/follow-ups/" + id);
        return assembler.detail(order, staff);
    }

    @Transactional
    public OpsDtos.FollowUpDetail cancel(AuthUser staff, Long id, String reason) {
        FollowUpOrder order = accessService.staffFollowUp(id);
        FollowUpStage from = order.getStage();
        if (from == FollowUpStage.CLOSED || from == FollowUpStage.CANCELLED) {
            throw ApiException.conflict("FOLLOW_UP_TERMINAL", "跟进单已结束");
        }
        order.setStage(FollowUpStage.CANCELLED);
        order.setCancelledAt(clock.instant());
        order.setCancelReason(reason);
        orderRepository.save(order);
        Demand demand = demandRepository.findById(order.getDemandId()).orElse(null);
        if (demand != null && demand.getStatus() != DemandStatus.COMPLETED) {
            demand.setStatus(DemandStatus.CANCELLED);
            demandRepository.save(demand);
        }
        addEvent(order, "CANCEL", from, FollowUpStage.CANCELLED, reason, staff);
        auditService.log("FOLLOW_UP_CANCEL", "FOLLOW_UP", id, null, reason);
        notificationService.notifyCustomer(order.getCustomerId(), NotificationType.FOLLOW_UP_UPDATED,
                "跟进单已取消 " + order.getOrderNo(), reason,
                "FOLLOW_UP", id, "/follow-ups/" + id);
        return assembler.detail(order, staff);
    }

    private void createQualityException(FollowUpOrder order, String note, AuthUser staff) {
        ExceptionCase item = new ExceptionCase();
        item.setCaseNo(numberGenerator.next("EX"));
        item.setCustomerId(order.getCustomerId());
        item.setDemandId(order.getDemandId());
        item.setFollowUpId(order.getId());
        item.setGroupBuyId(order.getGroupBuyId());
        item.setType(ExceptionType.QUALITY_ISSUE);
        item.setDescription("品控不合格：" + safe(note));
        item.setStatus(ExceptionStatus.OPEN);
        item.setOwnerId(staff.id());
        item.setOwnerName(staff.displayName());
        exceptionRepository.save(item);
        notificationService.notifyOperators(NotificationType.EXCEPTION_CREATED,
                "品控不合格 " + order.getOrderNo(), safe(note),
                "EXCEPTION", item.getId(), "/admin/exceptions/" + item.getId());
    }

    private void transition(FollowUpOrder order, FollowUpStage target, String action, String note, AuthUser staff) {
        FollowUpStage from = order.getStage();
        order.setStage(target);
        orderRepository.save(order);
        addEvent(order, action, from, target, note, staff);
        Demand demand = demandRepository.findById(order.getDemandId()).orElse(null);
        if (demand != null && (target == FollowUpStage.PROCUREMENT || target == FollowUpStage.QC
                || target == FollowUpStage.SHIPPING)) {
            demand.setStatus(DemandStatus.FOLLOW_UP);
            demandRepository.save(demand);
        }
        auditService.log(action, "FOLLOW_UP", order.getId(), null,
                java.util.Map.of("from", from.name(), "to", target.name(), "note", safe(note)));
        notificationService.notifyCustomer(order.getCustomerId(), NotificationType.FOLLOW_UP_UPDATED,
                "进度更新 " + order.getOrderNo(),
                "已进入" + stageLabel(target) + (note == null ? "" : "：" + note),
                "FOLLOW_UP", order.getId(), "/follow-ups/" + order.getId());
    }

    private void addEvent(FollowUpOrder order, String action, FollowUpStage from, FollowUpStage to,
                          String note, AuthUser staff) {
        FollowUpEvent event = new FollowUpEvent();
        event.setFollowUpId(order.getId());
        event.setAction(action);
        event.setFromStage(from);
        event.setToStage(to);
        event.setNote(note);
        event.setOperatorId(staff.id());
        event.setOperatorName(staff.displayName());
        eventRepository.save(event);
    }

    private void requireStage(FollowUpOrder order, FollowUpStage expected) {
        if (order.getStage() != expected) {
            throw ApiException.conflict("STAGE_INVALID",
                    "当前阶段为 " + order.getStage().name() + "，不能执行该操作");
        }
    }

    private String stageLabel(FollowUpStage stage) {
        return switch (stage) {
            case PENDING_VERIFICATION -> "待业务核实";
            case PROCUREMENT -> "采购处理中";
            case QC -> "品控处理中";
            case SHIPPING -> "运输中";
            case DELIVERED -> "已交付";
            case CLOSED -> "已关闭";
            case CANCELLED -> "已取消";
        };
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private int clamp(int size) {
        return size <= 0 ? 20 : Math.min(size, 100);
    }
}

package com.crossborder.procurement.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class OpsDtos {

    private OpsDtos() {
    }

    public record FollowUpSummary(
            Long id,
            String orderNo,
            Long customerId,
            String customerName,
            Long demandId,
            String demandNo,
            String sourceType,
            String stage,
            String productName,
            BigDecimal quantity,
            String unit,
            BigDecimal totalAmount,
            String currency,
            Instant updatedAt,
            boolean qcBlocked,
            boolean procurementBlocked
    ) {
    }

    public record FollowUpEventView(
            Long id,
            String action,
            String fromStage,
            String toStage,
            String note,
            String operatorName,
            Instant createdAt
    ) {
    }

    public record FollowUpDetail(
            Long id,
            String orderNo,
            Long customerId,
            String customerName,
            Long demandId,
            String demandNo,
            String sourceType,
            Long groupBuyId,
            String groupNo,
            String stage,
            String productName,
            String spec,
            BigDecimal quantity,
            String unit,
            BigDecimal totalAmount,
            String currency,
            String snapshotJson,
            boolean procurementPolicyOk,
            boolean paymentVerified,
            boolean goodsLocked,
            boolean procurementReleased,
            String qcResult,
            Instant qcCheckedAt,
            String qcNote,
            String qcImageUrl,
            String carrier,
            String trackingNo,
            Instant shippedAt,
            String deliveryNote,
            Instant deliveredAt,
            Instant closedAt,
            String cancelReason,
            Instant createdAt,
            Instant updatedAt,
            List<FollowUpEventView> events,
            List<ExceptionView> exceptions,
            List<String> allowedActions,
            String customerTimezone
    ) {
    }

    public record ReleaseRequest(
            boolean paymentVerified,
            boolean goodsLocked,
            boolean procurementReleased,
            @Size(max = 500) String note
    ) {
    }

    public record QcRequest(
            @NotBlank(message = "请选择品控结论") String result,
            @Size(max = 2000) String note,
            Long attachmentId
    ) {
    }

    public record ShipRequest(
            @NotBlank(message = "请填写物流方式") @Size(max = 80) String carrier,
            @NotBlank(message = "请填写运单号") @Size(max = 120) String trackingNo,
            Instant shippedAt,
            @Size(max = 500) String note
    ) {
    }

    public record DeliverRequest(@Size(max = 1000) String note) {
    }

    public record CloseRequest(@Size(max = 1000) String note) {
    }

    public record CancelRequest(@NotBlank(message = "请填写取消原因") @Size(max = 300) String reason) {
    }

    public record ExceptionCreateRequest(
            @NotBlank(message = "请选择异常类型") String type,
            @NotBlank(message = "请描述问题") @Size(max = 2000) String description,
            Long demandId,
            Long followUpId,
            Long groupBuyId
    ) {
    }

    public record ExceptionResolveRequest(
            @Size(max = 2000) String solution,
            @Size(max = 2000) String resolution,
            boolean changedTerms,
            String status
    ) {
    }

    public record ExceptionFeedbackRequest(
            @NotBlank(message = "请选择接受或拒绝") String decision,
            @Size(max = 1000) String feedback
    ) {
    }

    public record ExceptionView(
            Long id,
            String caseNo,
            Long customerId,
            String customerName,
            Long demandId,
            String demandNo,
            Long followUpId,
            Long groupBuyId,
            String type,
            String description,
            String status,
            String proposedSolution,
            boolean solutionChangedTerms,
            String customerFeedback,
            String customerDecision,
            String ownerName,
            String resolution,
            Instant resolvedAt,
            Instant createdAt,
            Instant updatedAt,
            List<String> allowedActions
    ) {
    }

    public record TextRequest(
            @NotBlank(message = "请输入内容")
            @Size(max = 2000, message = "内容不能超过 2000 字")
            String content
    ) {
    }

    public record ReasonRequest(
            @NotBlank(message = "请填写原因")
            @Size(max = 500, message = "原因不能超过 500 字")
            String reason
    ) {
    }

    public record NoteRequest(
            @Size(max = 2000, message = "说明不能超过 2000 字")
            String note
    ) {
    }

    public record NotificationView(
            Long id,
            String type,
            String title,
            String body,
            String bizType,
            Long bizId,
            String actionPath,
            boolean read,
            Instant createdAt
    ) {
    }

    public record AuditView(
            Long id,
            String actorName,
            String action,
            String objectType,
            Long objectId,
            String beforeJson,
            String afterJson,
            String extra,
            String ip,
            Instant createdAt
    ) {
    }

    public record WorkbenchView(
            long pendingInfo,
            long awaitingQuote,
            long acceptedPendingVerification,
            long groupsDue,
            long openExceptions,
            long activeCustomers,
            List<DemandDtos.Summary> pendingInfoList,
            List<DemandDtos.Summary> awaitingQuoteList,
            List<FollowUpSummary> acceptedList,
            List<GroupDtos.Summary> dueGroups
    ) {
    }

    public record MetricItem(String key, String label, long numerator, long denominator, Double rate) {
    }

    public record MetricsView(
            long totalDemands,
            long quotableDemands,
            long quotedDemands,
            long acceptedDemands,
            long closedGroups,
            long moqReachedGroups,
            long formedGroups,
            long followUps,
            long procuredFollowUps,
            List<MetricItem> metrics
    ) {
    }
}

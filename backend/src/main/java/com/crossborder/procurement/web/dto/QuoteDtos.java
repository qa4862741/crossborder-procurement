package com.crossborder.procurement.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class QuoteDtos {

    private QuoteDtos() {
    }

    public record FeeInput(
            @NotBlank(message = "请填写费用名称")
            @Size(max = 80)
            String name,
            @NotNull
            @DecimalMin(value = "0", message = "费用不能为负数")
            BigDecimal amount,
            @NotBlank(message = "请选择费用口径")
            String inclusion,
            @Size(max = 24)
            String payer,
            @Size(max = 200)
            String note
    ) {
    }

    public record SaveRequest(
            @NotBlank(message = "请选择报价类型")
            String quoteType,
            @NotBlank(message = "请填写对客商品名称")
            @Size(max = 200)
            String productName,
            @Size(max = 2000)
            String spec,
            Long imageAttachmentId,
            @NotNull(message = "请填写数量")
            @DecimalMin(value = "0.01", message = "数量必须大于 0")
            BigDecimal quantity,
            @NotBlank(message = "请填写单位")
            @Size(max = 24)
            String unit,
            @NotNull(message = "请填写单价")
            @DecimalMin(value = "0", message = "单价不能为负数")
            BigDecimal unitPrice,
            @NotNull
            @DecimalMin(value = "0", message = "运费不能为负数")
            BigDecimal shippingFee,
            @NotNull
            @DecimalMin(value = "0", message = "税费不能为负数")
            BigDecimal taxFee,
            @NotNull
            @DecimalMin(value = "0", message = "服务费不能为负数")
            BigDecimal serviceFee,
            @NotNull
            @DecimalMin(value = "0", message = "折扣不能为负数")
            BigDecimal discount,
            @NotBlank(message = "请填写币种")
            @Size(max = 8)
            String currency,
            @DecimalMin(value = "0", message = "MOQ 不能为负数")
            BigDecimal customerMoq,
            boolean hasUnknownCost,
            boolean feesVerified,
            @NotBlank(message = "请填写交付目的地")
            @Size(max = 300)
            String destination,
            @Size(max = 2000)
            String deliveryTerms,
            Integer leadTimeDays,
            @NotNull(message = "请填写报价有效期")
            Instant validUntil,
            @NotBlank(message = "请填写展示时区")
            @Size(max = 64)
            String validTimezone,
            @Size(max = 4000)
            String termsText,
            List<FeeInput> fees
    ) {
    }

    public record FeeView(
            Long id,
            String name,
            BigDecimal amount,
            String inclusion,
            String payer,
            String note
    ) {
    }

    public record VersionView(
            Long id,
            Integer versionNo,
            String quoteType,
            String productName,
            String spec,
            Long imageAttachmentId,
            String imageUrl,
            BigDecimal quantity,
            String unit,
            BigDecimal unitPrice,
            BigDecimal subtotal,
            BigDecimal shippingFee,
            BigDecimal taxFee,
            BigDecimal serviceFee,
            BigDecimal discount,
            BigDecimal totalAmount,
            String currency,
            BigDecimal customerMoq,
            boolean hasUnknownCost,
            boolean feesVerified,
            String destination,
            String deliveryTerms,
            Integer leadTimeDays,
            Instant validUntil,
            String validTimezone,
            String termsText,
            String status,
            String withdrawReason,
            Instant publishedAt,
            List<FeeView> fees
    ) {
    }

    public record ShippingStandardView(
            Long id,
            Long quoteId,
            String note,
            Long uploadedBy,
            String uploadedByName,
            Instant uploadedAt,
            Instant updatedAt,
            List<DemandDtos.AttachmentView> attachments
    ) {
    }

    public record ShippingStandardSaveRequest(
            @Size(max = 4000, message = "出货标准说明不能超过 4000 字")
            String note,
            List<Long> attachmentIds
    ) {
    }

    public record Detail(
            Long id,
            String quoteNo,
            Long demandId,
            String status,
            Integer currentVersionNo,
            VersionView currentVersion,
            List<VersionView> history,
            ShippingStandardView shippingStandard
    ) {
    }

    public record AcceptRequest(
            @NotNull(message = "缺少报价版本号")
            Integer versionNo,
            @NotNull(message = "缺少需求版本号")
            Integer expectedDemandVersionNo
    ) {
    }

    public record AdjustmentRequest(
            @NotBlank(message = "请说明需要调整的内容")
            @Size(max = 1000)
            String note
    ) {
    }

    public record DeclineRequest(
            @Size(max = 500)
            String reason
    ) {
    }

    public record WithdrawRequest(
            @NotBlank(message = "请填写撤回原因")
            @Size(max = 300)
            String reason
    ) {
    }

    public record AcceptanceView(
            Long id,
            Long quoteId,
            Integer versionNo,
            String productName,
            BigDecimal quantity,
            String unit,
            BigDecimal totalAmount,
            String currency,
            Instant acceptedAt,
            Long followUpId,
            String followUpStage
    ) {
    }
}

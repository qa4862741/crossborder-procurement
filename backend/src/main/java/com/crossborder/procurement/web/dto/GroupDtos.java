package com.crossborder.procurement.web.dto;

import com.crossborder.procurement.domain.enums.GroupScope;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class GroupDtos {

    private GroupDtos() {
    }

    public record SaveRequest(
            @NotBlank(message = "请填写团标题")
            @Size(max = 200)
            String title,
            @Size(max = 64)
            String skuCode,
            @NotBlank(message = "请填写商品名称")
            @Size(max = 200)
            String productName,
            @Size(max = 2000)
            String spec,
            Long imageAttachmentId,
            @NotBlank(message = "请填写计量单位")
            @Size(max = 24)
            String unit,
            @NotNull(message = "请填写数量步长")
            @DecimalMin(value = "1", message = "步长必须大于等于 1")
            BigDecimal stepQty,
            @NotNull(message = "请填写团 MOQ")
            @DecimalMin(value = "1", message = "MOQ 必须大于等于 1")
            BigDecimal moq,
            @NotNull(message = "请填写单客户最小参与量")
            @DecimalMin(value = "1", message = "最小参与量必须大于等于 1")
            BigDecimal minParticipantQty,
            @NotNull(message = "请填写价格")
            @DecimalMin(value = "0", message = "价格不能为负数")
            BigDecimal priceAmount,
            @NotBlank(message = "请填写币种")
            @Size(max = 8)
            String currency,
            @Size(max = 2000)
            String priceTerms,
            /* Nullable for backward compatibility: omitted scope defaults to OVERSEAS. */
            GroupScope scope,
            /* Required for OVERSEAS; ignored/fixed to CN for DOMESTIC. */
            @Size(max = 8)
            String destinationCountry,
            @Size(max = 300)
            String destinationDetail,
            @DecimalMin(value = "0", message = "邮费不能为负数")
            BigDecimal shippingFee,
            @NotNull(message = "请填写截止时间")
            Instant deadlineAt,
            @NotBlank(message = "请填写截止时区")
            @Size(max = 64)
            String deadlineTimezone,
            @Size(max = 2000)
            String exitRule,
            @Size(max = 2000)
            String failureRule,
            @Size(max = 2000)
            String serviceTerms
    ) {
    }

    public record JoinRequest(
            @NotNull(message = "请填写参与数量")
            @DecimalMin(value = "1", message = "参与数量必须大于等于 1")
            BigDecimal quantity,
            Long demandId
    ) {
    }

    public record UpdateRequest(
            @NotNull(message = "请填写参与数量")
            @DecimalMin(value = "1", message = "参与数量必须大于等于 1")
            BigDecimal quantity,
            @NotNull(message = "缺少参与记录版本号")
            Integer expectedVersion
    ) {
    }

    public record ParticipantView(
            Long id,
            Long customerId,
            String customerName,
            String customerCode,
            Long demandId,
            String demandNo,
            BigDecimal quantity,
            String status,
            Integer termsVersion,
            Instant joinedAt,
            Instant updatedAt
    ) {
    }

    public record Summary(
            Long id,
            String groupNo,
            String status,
            String title,
            String productName,
            String unit,
            BigDecimal moq,
            BigDecimal totalQuantity,
            BigDecimal frozenTotalQty,
            Integer frozenParticipantCount,
            Boolean frozenMoqReached,
            boolean moqReached,
            Instant deadlineAt,
            String deadlineTimezone,
            BigDecimal priceAmount,
            String currency,
            String imageUrl,
            BigDecimal myQuantity,
            String myStatus,
            Boolean procurementPaused,
            String result,
            String scope,
            BigDecimal shippingFee
    ) {
    }

    public record Detail(
            Long id,
            String groupNo,
            String status,
            String title,
            String skuCode,
            String productName,
            String spec,
            String imageUrl,
            String unit,
            BigDecimal stepQty,
            BigDecimal moq,
            BigDecimal minParticipantQty,
            BigDecimal priceAmount,
            String currency,
            String priceTerms,
            String destinationCountry,
            String destinationDetail,
            Instant deadlineAt,
            String deadlineTimezone,
            String exitRule,
            String failureRule,
            String serviceTerms,
            Integer termsVersion,
            Instant publishedAt,
            Instant closedAt,
            BigDecimal totalQuantity,
            boolean moqReached,
            Integer participantCount,
            BigDecimal frozenTotalQty,
            Integer frozenParticipantCount,
            Boolean frozenMoqReached,
            BigDecimal currentEffectiveQty,
            Boolean procurementPaused,
            String pauseReason,
            String result,
            String resultReason,
            BigDecimal myQuantity,
            String myStatus,
            Long myParticipationId,
            Integer myParticipationVersion,
            Long myDemandId,
            List<ParticipantView> participants,
            List<String> allowedActions,
            String scope,
            BigDecimal shippingFee
    ) {
    }

    public record ResultRequest(
            @NotNull(message = "请选择成团或失败")
            Boolean formed,
            @NotBlank(message = "请填写结果原因")
            @Size(max = 500)
            String reason
    ) {
    }
}

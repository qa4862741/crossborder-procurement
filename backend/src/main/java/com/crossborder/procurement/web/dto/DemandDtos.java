package com.crossborder.procurement.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class DemandDtos {

    private DemandDtos() {
    }

    public record CreateRequest(
            @NotBlank(message = "请填写商品名称")
            @Size(max = 200, message = "商品名称不能超过 200 字")
            String title,
            @Size(max = 120)
            String brand,
            @Size(max = 2000, message = "描述不能超过 2000 字")
            String description,
            @Size(max = 2000, message = "规格不能超过 2000 字")
            String spec,
            // 首版允许先提交图片和联系信息，数量/单位/规格/目的地可待补充
            @DecimalMin(value = "0.01", message = "数量必须大于 0")
            BigDecimal quantity,
            @Size(max = 24)
            String unit,
            @Size(max = 8)
            String destinationCountry,
            @Size(max = 80)
            String destinationCity,
            @Size(max = 300)
            String destinationDetail,
            @Size(max = 32)
            String shippingMethod,
            List<Long> attachmentIds
    ) {
    }

    public record UpdateRequest(
            @NotBlank(message = "请填写商品名称")
            @Size(max = 200)
            String title,
            @Size(max = 120)
            String brand,
            @Size(max = 2000)
            String description,
            @Size(max = 2000)
            String spec,
            @NotNull(message = "请填写采购数量")
            @DecimalMin(value = "0.01", message = "数量必须大于 0")
            BigDecimal quantity,
            @NotBlank(message = "请填写计量单位")
            @Size(max = 24)
            String unit,
            @Size(max = 8)
            String destinationCountry,
            @Size(max = 80)
            String destinationCity,
            @Size(max = 300)
            String destinationDetail,
            @Size(max = 32)
            String shippingMethod,
            List<Long> attachmentIds,
            @NotNull(message = "缺少需求版本号")
            Integer expectedVersionNo
    ) {
    }

    public record MessageRequest(
            @NotBlank(message = "请输入内容")
            @Size(max = 2000, message = "内容不能超过 2000 字")
            String content
    ) {
    }

    public record VersionView(
            Long id,
            Integer versionNo,
            String title,
            String brand,
            String description,
            String spec,
            BigDecimal quantity,
            String unit,
            String destinationCountry,
            String destinationCity,
            String destinationDetail,
            String shippingMethod,
            Instant createdAt
    ) {
    }

    public record MessageView(
            Long id,
            String authorType,
            String authorName,
            String content,
            boolean internalOnly,
            Instant createdAt
    ) {
    }

    public record AttachmentView(
            Long id,
            String fileName,
            String contentType,
            long sizeBytes,
            String url
    ) {
    }

    public record Summary(
            Long id,
            String demandNo,
            String status,
            String title,
            BigDecimal quantity,
            String unit,
            String destination,
            Integer currentVersionNo,
            Instant updatedAt,
            String imageUrl,
            Long quoteId,
            String quoteStatus,
            boolean needsInfo
    ) {
    }

    public record Detail(
            Long id,
            String demandNo,
            String status,
            String source,
            String customerName,
            Integer currentVersionNo,
            Instant createdAt,
            Instant updatedAt,
            VersionView currentVersion,
            List<VersionView> versions,
            List<MessageView> messages,
            List<AttachmentView> attachments,
            QuoteDtos.Detail quote,
            Long followUpId,
            Long groupBuyId,
            Long participationId,
            String customerTimezone,
            List<String> allowedActions
    ) {
    }
}

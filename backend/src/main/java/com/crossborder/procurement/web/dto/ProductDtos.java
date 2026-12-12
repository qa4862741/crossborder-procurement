package com.crossborder.procurement.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public final class ProductDtos {

    private ProductDtos() {
    }

    public record SaveRequest(
            @NotBlank(message = "请填写商品名称")
            @Size(max = 200)
            String name,
            @Size(max = 240)
            String subtitle,
            @Size(max = 4000)
            String description,
            @NotBlank(message = "请填写商品分类")
            @Size(max = 80)
            String category,
            @Size(max = 80)
            String brand,
            @Size(max = 64)
            String sku,
            @Size(max = 4000)
            String spec,
            @NotBlank(message = "请填写计量单位")
            @Size(max = 24)
            String unit,
            @NotNull(message = "请填写参考 MOQ")
            @DecimalMin(value = "0.01", message = "MOQ 必须大于 0")
            BigDecimal moq,
            @NotNull(message = "请填写参考价格")
            @DecimalMin(value = "0", message = "价格不能为负数")
            BigDecimal priceAmount,
            @NotBlank(message = "请填写币种")
            @Size(max = 8)
            String currency,
            @Size(max = 300)
            String priceNote,
            Long imageAttachmentId
    ) {
    }

    public record View(
            Long id,
            String productNo,
            String name,
            String subtitle,
            String description,
            String category,
            String brand,
            String sku,
            String spec,
            String unit,
            BigDecimal moq,
            BigDecimal priceAmount,
            String currency,
            String priceNote,
            Long imageAttachmentId,
            String imageUrl,
            String status,
            Instant publishedAt,
            Instant updatedAt
    ) {
    }
}

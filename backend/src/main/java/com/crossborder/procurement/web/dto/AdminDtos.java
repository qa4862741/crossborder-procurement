package com.crossborder.procurement.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

public final class AdminDtos {

    private AdminDtos() {
    }

    public record SourcingView(
            Long id,
            Long demandId,
            String skuCode,
            String productName,
            String spec,
            String unit,
            Long imageAttachmentId,
            String imageUrl,
            String supplierRef,
            java.math.BigDecimal costAmount,
            String costCurrency,
            java.math.BigDecimal moq,
            String supplyStatus,
            java.time.Instant verifiedAt,
            String note,
            java.time.Instant updatedAt
    ) {
    }

    public record SourcingRequest(
            @Size(max = 64) String skuCode,
            @NotBlank(message = "请填写商品名称") @Size(max = 200) String productName,
            @Size(max = 2000) String spec,
            @NotBlank(message = "请填写单位") @Size(max = 24) String unit,
            Long imageAttachmentId,
            @Size(max = 160) String supplierRef,
            java.math.BigDecimal costAmount,
            @Size(max = 8) String costCurrency,
            java.math.BigDecimal moq,
            @Size(max = 32) String supplyStatus,
            @Size(max = 2000) String note
    ) {
    }

    public record AdminDemandDetail(
            DemandDtos.Detail demand,
            AuthDtos.CustomerView customer,
            SourcingView sourcing,
            boolean procurementPolicyConfigured,
            String procurementPolicyNote
    ) {
    }

    public record CustomerCreateRequest(
            @NotBlank(message = "请填写主体编号") @Size(max = 32) String code,
            @NotBlank(message = "请填写主体名称") @Size(max = 160) String name,
            @Size(max = 80) String contactName,
            @Size(max = 160) String contactChannel,
            @NotBlank(message = "请填写国家") @Size(max = 8) String country,
            @NotBlank(message = "请选择客群") String segment,
            @Size(max = 64) String timezone
    ) {
    }

    public record UserCreateRequest(
            @NotBlank(message = "请填写登录名") @Size(max = 64) String username,
            @NotBlank(message = "请填写初始密码") @Size(min = 8, max = 64, message = "密码至少 8 位") String password,
            @NotBlank(message = "请填写显示名称") @Size(max = 80) String displayName,
            @NotNull(message = "请选择角色") String role,
            Long customerId
    ) {
    }

    public record WithdrawalApprovalRequest(
            @NotBlank(message = "请填写撤回原因")
            @Size(max = 500, message = "原因不能超过 500 字")
            String reason,
            java.math.BigDecimal quantity
    ) {
    }

    public record StatusRequest(
            @NotNull(message = "请选择状态") String status,
            @Size(max = 200) String reason
    ) {
    }

    public record SettingsRequest(@NotNull Map<String, String> values) {
    }

    public record PasswordResetRequest(
            @NotBlank(message = "请填写新密码") @Size(min = 8, max = 64, message = "密码至少 8 位") String password
    ) {
    }

    public record CustomerViewWithUsers(
            AuthDtos.CustomerView customer,
            java.util.List<AuthDtos.UserView> users
    ) {
    }

    public record EmailHolder(@Email String email) {
    }
}

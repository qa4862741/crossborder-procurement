package com.crossborder.procurement.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "请输入用户名") String username,
            @NotBlank(message = "请输入密码") String password
    ) {
    }

    public record RegisterRequest(
            @NotBlank(message = "请输入公司名称")
            @Size(max = 160)
            String companyName,
            @NotBlank(message = "请输入联系人")
            @Size(max = 80)
            String contactName,
            @NotBlank(message = "请输入用户名")
            @Pattern(regexp = "^[A-Za-z0-9._-]{4,32}$",
                    message = "用户名需为 4-32 位字母、数字、点、下划线或短横线")
            String username,
            @NotBlank(message = "请输入密码")
            @Size(min = 8, max = 72, message = "密码长度需为 8-72 位")
            String password,
            @NotBlank(message = "请输入国家")
            @Size(max = 8)
            String country,
            @Size(max = 160)
            String contactChannel,
            @Size(max = 64)
            String timezone
    ) {
    }

    public record UserView(
            Long id,
            String username,
            String displayName,
            String role,
            Long customerId,
            String status
    ) {
    }

    public record UpdateProfileRequest(
            @NotBlank(message = "请输入昵称")
            @Size(max = 80)
            String nickname,
            @NotBlank(message = "请输入国家")
            @Size(max = 8)
            String country,
            @NotBlank(message = "请输入公司名称")
            @Size(max = 160)
            String companyName,
            @NotBlank(message = "请输入用户名")
            @Pattern(regexp = "^[A-Za-z0-9._-]{4,32}$",
                    message = "用户名需为 4-32 位字母、数字、点、下划线或短横线")
            String username
    ) {
    }

    public record CustomerView(
            Long id,
            String code,
            String name,
            String contactName,
            String contactChannel,
            String country,
            String segment,
            String timezone,
            String status
    ) {
    }

    public record LoginResponse(
            String token,
            String tokenType,
            long expiresInSeconds,
            UserView user,
            CustomerView customer
    ) {
    }

    public record MeResponse(UserView user, CustomerView customer) {
    }
}

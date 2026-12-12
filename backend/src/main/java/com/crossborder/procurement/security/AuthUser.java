package com.crossborder.procurement.security;

import com.crossborder.procurement.domain.enums.UserRole;

public record AuthUser(
        Long id,
        String username,
        String displayName,
        UserRole role,
        Long customerId
) {
    public boolean isCustomer() {
        return role == UserRole.CUSTOMER;
    }

    public boolean isStaff() {
        return role == UserRole.OPERATOR || role == UserRole.ADMIN;
    }
}

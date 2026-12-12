package com.crossborder.procurement.security;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.domain.enums.UserRole;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {

    public AuthUser require() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthUser user)) {
            throw ApiException.unauthorized("请先登录");
        }
        return user;
    }

    public AuthUser requireCustomer() {
        AuthUser user = require();
        if (user.role() != UserRole.CUSTOMER || user.customerId() == null) {
            throw ApiException.forbidden("该接口仅限客户账号");
        }
        return user;
    }

    public Long customerId() {
        return requireCustomer().customerId();
    }

    public boolean isStaff() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof AuthUser user && user.isStaff();
    }
}

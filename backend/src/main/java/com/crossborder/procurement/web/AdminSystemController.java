package com.crossborder.procurement.web;

import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.AdminService;
import com.crossborder.procurement.web.dto.AdminDtos;
import com.crossborder.procurement.web.dto.AuthDtos;
import com.crossborder.procurement.web.dto.OpsDtos;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminSystemController {

    private final AdminService adminService;
    private final CurrentUser currentUser;

    @GetMapping("/customers")
    public List<AdminDtos.CustomerViewWithUsers> customers() {
        return adminService.customers();
    }

    @PostMapping("/customers")
    public AdminDtos.CustomerViewWithUsers createCustomer(
            @Valid @RequestBody AdminDtos.CustomerCreateRequest request) {
        return adminService.createCustomer(currentUser.require(), request);
    }

    @PostMapping("/customers/{id}/status")
    public AdminDtos.CustomerViewWithUsers updateCustomerStatus(
            @PathVariable Long id, @Valid @RequestBody AdminDtos.StatusRequest request) {
        return adminService.updateCustomerStatus(currentUser.require(), id, request);
    }

    @GetMapping("/users")
    public List<AuthDtos.UserView> users() {
        return adminService.users();
    }

    @PostMapping("/users")
    public AuthDtos.UserView createUser(@Valid @RequestBody AdminDtos.UserCreateRequest request) {
        return adminService.createUser(currentUser.require(), request);
    }

    @PostMapping("/users/{id}/status")
    public AuthDtos.UserView updateUserStatus(@PathVariable Long id,
                                              @Valid @RequestBody AdminDtos.StatusRequest request) {
        return adminService.updateUserStatus(currentUser.require(), id, request);
    }

    @PostMapping("/users/{id}/reset-password")
    public void resetPassword(@PathVariable Long id,
                              @Valid @RequestBody AdminDtos.PasswordResetRequest request) {
        adminService.resetPassword(currentUser.require(), id, request.password());
    }

    @GetMapping("/settings")
    public Map<String, String> settings() {
        return adminService.settings();
    }

    @PutMapping("/settings")
    public Map<String, String> updateSettings(@RequestBody Map<String, String> values) {
        return adminService.updateSettings(currentUser.require(), values);
    }

    @GetMapping("/audit-logs")
    public PageResponse<OpsDtos.AuditView> auditLogs(
            @RequestParam(required = false) String objectType,
            @RequestParam(required = false) Long objectId,
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminService.auditLogs(objectType, objectId, action, page, size);
    }
}

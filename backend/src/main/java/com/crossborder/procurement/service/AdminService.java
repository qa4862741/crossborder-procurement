package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.AppUser;
import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.SourcingRecord;
import com.crossborder.procurement.domain.enums.AccountStatus;
import com.crossborder.procurement.domain.enums.AttachmentOwnerType;
import com.crossborder.procurement.domain.enums.CustomerSegment;
import com.crossborder.procurement.domain.enums.CustomerStatus;
import com.crossborder.procurement.domain.enums.DemandStatus;
import com.crossborder.procurement.domain.enums.FollowUpStage;
import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.UserRole;
import com.crossborder.procurement.repo.AppUserRepository;
import com.crossborder.procurement.repo.AuditLogRepository;
import com.crossborder.procurement.repo.CustomerRepository;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.ExceptionCaseRepository;
import com.crossborder.procurement.repo.FollowUpOrderRepository;
import com.crossborder.procurement.repo.GroupBuyRepository;
import com.crossborder.procurement.repo.SourcingRecordRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.web.dto.AdminDtos;
import com.crossborder.procurement.web.dto.DemandDtos;
import com.crossborder.procurement.web.dto.OpsDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminService {

    private static final List<String> SETTING_KEYS = List.of(
            SettingService.PROCUREMENT_POLICY_CONFIGURED,
            SettingService.PROCUREMENT_POLICY_NOTE,
            SettingService.PLATFORM_NAME);

    private final CustomerRepository customerRepository;
    private final AppUserRepository userRepository;
    private final DemandRepository demandRepository;
    private final SourcingRecordRepository sourcingRepository;
    private final FollowUpOrderRepository followUpRepository;
    private final GroupBuyRepository groupRepository;
    private final ExceptionCaseRepository exceptionRepository;
    private final AuditLogRepository auditRepository;
    private final AuthService authService;
    private final DemandAssembler demandAssembler;
    private final OpsAssembler opsAssembler;
    private final GroupAssembler groupAssembler;
    private final AttachmentService attachmentService;
    private final SettingService settingService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Transactional(readOnly = true)
    public OpsDtos.WorkbenchView workbench() {
        long pendingInfo = demandRepository.countByStatus(DemandStatus.NEED_INFO);
        List<Demand> awaiting = demandRepository.findAwaitingQuote(
                List.of(DemandStatus.SUBMITTED, DemandStatus.PROCESSING));
        long acceptedPending = followUpRepository.countByStage(FollowUpStage.PENDING_VERIFICATION);
        long groupsDue = groupRepository.countByStatus(GroupBuyStatus.CLOSED_PENDING_VERIFICATION);
        long openExceptions = exceptionRepository.countByStatus(
                com.crossborder.procurement.domain.enums.ExceptionStatus.OPEN)
                + exceptionRepository.countByStatus(
                com.crossborder.procurement.domain.enums.ExceptionStatus.IN_PROGRESS);
        long activeCustomers = customerRepository.countByStatus(CustomerStatus.ACTIVE);

        List<DemandDtos.Summary> pendingInfoList = demandRepository
                .search(DemandStatus.NEED_INFO, null, PageRequest.of(0, 8)).getContent().stream()
                .map(demandAssembler::summary).toList();
        List<DemandDtos.Summary> awaitingList = awaiting.stream().limit(8)
                .map(demandAssembler::summary).toList();
        List<OpsDtos.FollowUpSummary> acceptedList = followUpRepository
                .search(FollowUpStage.PENDING_VERIFICATION, null, PageRequest.of(0, 8)).getContent().stream()
                .map(opsAssembler::summary).toList();
        List<com.crossborder.procurement.web.dto.GroupDtos.Summary> dueGroups = groupRepository
                .search(GroupBuyStatus.CLOSED_PENDING_VERIFICATION, null, null, PageRequest.of(0, 8)).getContent()
                .stream().map(group -> groupAssembler.summary(group, null)).toList();

        return new OpsDtos.WorkbenchView(pendingInfo, awaiting.size(), acceptedPending, groupsDue,
                openExceptions, activeCustomers, pendingInfoList, awaitingList, acceptedList, dueGroups);
    }

    @Transactional(readOnly = true)
    public PageResponse<DemandDtos.Summary> listDemands(DemandStatus status, String q, int page, int size) {
        return PageResponse.of(demandRepository.search(status, blankToNull(q),
                PageRequest.of(Math.max(page, 0), clamp(size))).map(demandAssembler::summary));
    }

    @Transactional(readOnly = true)
    public AdminDtos.AdminDemandDetail demandDetail(AuthUser staff, Long id) {
        Demand demand = demandRepository.findById(id).orElseThrow(() -> ApiException.notFound("需求不存在"));
        Customer customer = customerRepository.findById(demand.getCustomerId()).orElse(null);
        SourcingRecord sourcing = sourcingRepository.findByDemandId(id).orElse(null);
        return new AdminDtos.AdminDemandDetail(
                demandAssembler.detail(demand, staff),
                customer == null ? null : authService.toView(customer),
                sourcing == null ? null : sourcingView(sourcing),
                settingService.getBoolean(SettingService.PROCUREMENT_POLICY_CONFIGURED),
                settingService.get(SettingService.PROCUREMENT_POLICY_NOTE, null));
    }

    @Transactional
    public AdminDtos.AdminDemandDetail upsertSourcing(AuthUser staff, Long demandId,
                                                       AdminDtos.SourcingRequest request) {
        Demand demand = demandRepository.findById(demandId)
                .orElseThrow(() -> ApiException.notFound("需求不存在"));
        SourcingRecord record = sourcingRepository.findByDemandId(demandId).orElseGet(SourcingRecord::new);
        Object before = record.getId() == null ? null : sourcingView(record);
        record.setDemandId(demandId);
        record.setSkuCode(request.skuCode());
        record.setProductName(request.productName().trim());
        record.setSpec(request.spec());
        record.setUnit(request.unit().trim());
        record.setImageAttachmentId(request.imageAttachmentId());
        record.setSupplierRef(request.supplierRef());
        record.setCostAmount(request.costAmount());
        record.setCostCurrency(request.costCurrency());
        record.setMoq(request.moq());
        record.setSupplyStatus(request.supplyStatus());
        record.setVerifiedAt(clock.instant());
        record.setNote(request.note());
        record.setCreatedBy(staff.id());
        record = sourcingRepository.save(record);
        if (request.imageAttachmentId() != null) {
            attachmentService.bind(List.of(request.imageAttachmentId()),
                    AttachmentOwnerType.SOURCING, record.getId(), staff);
        }
        auditService.log("SOURCING_UPSERT", "DEMAND", demandId, before, sourcingView(record),
                "internal only");
        return demandDetail(staff, demand.getId());
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.CustomerViewWithUsers> customers() {
        List<AdminDtos.CustomerViewWithUsers> result = new ArrayList<>();
        for (Customer customer : customerRepository.findAllByOrderByIdDesc()) {
            List<com.crossborder.procurement.web.dto.AuthDtos.UserView> users = userRepository
                    .findByCustomerIdOrderByIdAsc(customer.getId()).stream()
                    .map(authService::toView).toList();
            result.add(new AdminDtos.CustomerViewWithUsers(authService.toView(customer), users));
        }
        return result;
    }

    @Transactional
    public AdminDtos.CustomerViewWithUsers createCustomer(AuthUser staff, AdminDtos.CustomerCreateRequest request) {
        if (customerRepository.findByCode(request.code().trim()).isPresent()) {
            throw ApiException.conflict("CUSTOMER_CODE_EXISTS", "主体编号已存在");
        }
        Customer customer = new Customer();
        customer.setCode(request.code().trim().toUpperCase());
        customer.setName(request.name().trim());
        customer.setContactName(request.contactName());
        customer.setContactChannel(request.contactChannel());
        customer.setCountry(request.country().trim().toUpperCase());
        customer.setSegment(parseSegment(request.segment()));
        customer.setTimezone(request.timezone() == null || request.timezone().isBlank()
                ? "Europe/Istanbul" : request.timezone().trim());
        customer.setStatus(CustomerStatus.ACTIVE);
        customerRepository.save(customer);
        auditService.log("CUSTOMER_CREATE", "CUSTOMER", customer.getId(), null, authService.toView(customer));
        return new AdminDtos.CustomerViewWithUsers(authService.toView(customer), List.of());
    }

    @Transactional
    public AdminDtos.CustomerViewWithUsers updateCustomerStatus(AuthUser staff, Long customerId,
                                                                AdminDtos.StatusRequest request) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> ApiException.notFound("客户主体不存在"));
        CustomerStatus status;
        try {
            status = CustomerStatus.valueOf(request.status().trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("STATUS_INVALID", "客户状态不合法");
        }
        CustomerStatus before = customer.getStatus();
        customer.setStatus(status);
        customerRepository.save(customer);
        auditService.log("CUSTOMER_STATUS_CHANGE", "CUSTOMER", customerId,
                Map.of("status", before.name()), Map.of("status", status.name()), request.reason());
        return new AdminDtos.CustomerViewWithUsers(authService.toView(customer), List.of());
    }

    @Transactional(readOnly = true)
    public List<com.crossborder.procurement.web.dto.AuthDtos.UserView> users() {
        return userRepository.findAllByOrderByIdDesc().stream().map(authService::toView).toList();
    }

    @Transactional
    public com.crossborder.procurement.web.dto.AuthDtos.UserView createUser(AuthUser staff,
                                                                            AdminDtos.UserCreateRequest request) {
        String username = request.username().trim();
        if (userRepository.findByUsername(username).isPresent()) {
            throw ApiException.conflict("USERNAME_EXISTS", "登录名已存在");
        }
        UserRole role;
        try {
            role = UserRole.valueOf(request.role().trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("ROLE_INVALID", "角色不合法");
        }
        if (role == UserRole.CUSTOMER) {
            if (request.customerId() == null) {
                throw ApiException.badRequest("CUSTOMER_REQUIRED", "客户账号必须绑定客户主体");
            }
            customerRepository.findById(request.customerId())
                    .orElseThrow(() -> ApiException.notFound("客户主体不存在"));
        } else if (request.customerId() != null) {
            throw ApiException.badRequest("CUSTOMER_NOT_ALLOWED", "运营或管理员账号不能绑定客户主体");
        }
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        user.setRole(role);
        user.setCustomerId(request.customerId());
        user.setStatus(AccountStatus.ACTIVE);
        userRepository.save(user);
        auditService.log("USER_CREATE", "USER", user.getId(), null, authService.toView(user));
        return authService.toView(user);
    }

    @Transactional
    public com.crossborder.procurement.web.dto.AuthDtos.UserView updateUserStatus(AuthUser staff, Long userId,
                                                                                   AdminDtos.StatusRequest request) {
        if (staff.id().equals(userId)) {
            throw ApiException.conflict("SELF_DISABLE", "不能停用当前登录账号");
        }
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("账号不存在"));
        AccountStatus status;
        try {
            status = AccountStatus.valueOf(request.status().trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("STATUS_INVALID", "账号状态不合法");
        }
        AccountStatus before = user.getStatus();
        user.setStatus(status);
        userRepository.save(user);
        auditService.log("USER_STATUS_CHANGE", "USER", userId,
                Map.of("status", before.name()), Map.of("status", status.name()), request.reason());
        return authService.toView(user);
    }

    @Transactional
    public void resetPassword(AuthUser staff, Long userId, String newPassword) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("账号不存在"));
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        auditService.log("USER_PASSWORD_RESET", "USER", userId, null, null, "by=" + staff.username());
    }

    @Transactional(readOnly = true)
    public Map<String, String> settings() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put(SettingService.PROCUREMENT_POLICY_CONFIGURED, "false");
        values.put(SettingService.PROCUREMENT_POLICY_NOTE, "");
        values.put(SettingService.PLATFORM_NAME, "锐采 RiPick");
        values.putAll(settingService.all());
        return values;
    }

    @Transactional
    public Map<String, String> updateSettings(AuthUser staff, Map<String, String> values) {
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (!SETTING_KEYS.contains(entry.getKey())) {
                throw ApiException.badRequest("SETTING_UNKNOWN", "未知配置项：" + entry.getKey());
            }
            settingService.set(entry.getKey(), entry.getValue(), staff.id());
        }
        auditService.log("SETTINGS_UPDATE", "SYSTEM", null, null, values);
        return settings();
    }

    @Transactional(readOnly = true)
    public PageResponse<OpsDtos.AuditView> auditLogs(String objectType, Long objectId, String action,
                                                     int page, int size) {
        return PageResponse.of(auditRepository.search(blankToNull(objectType), objectId, blankToNull(action),
                PageRequest.of(Math.max(page, 0), clamp(size))).map(opsAssembler::auditView));
    }

    private AdminDtos.SourcingView sourcingView(SourcingRecord record) {
        String imageUrl = record.getImageAttachmentId() == null ? null
                : attachmentService.publicUrl(record.getImageAttachmentId());
        return new AdminDtos.SourcingView(record.getId(), record.getDemandId(), record.getSkuCode(),
                record.getProductName(), record.getSpec(), record.getUnit(), record.getImageAttachmentId(),
                imageUrl, record.getSupplierRef(), record.getCostAmount(), record.getCostCurrency(),
                record.getMoq(), record.getSupplyStatus(), record.getVerifiedAt(), record.getNote(),
                record.getUpdatedAt());
    }

    private CustomerSegment parseSegment(String value) {
        try {
            return CustomerSegment.valueOf(value.trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("SEGMENT_INVALID", "客群只能是 SMALL_B 或 MID_SELLER");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private int clamp(int size) {
        return size <= 0 ? 20 : Math.min(size, 100);
    }
}

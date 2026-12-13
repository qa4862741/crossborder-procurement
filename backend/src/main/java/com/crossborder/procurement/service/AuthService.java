package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.domain.AppUser;
import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.enums.AccountStatus;
import com.crossborder.procurement.domain.enums.CustomerSegment;
import com.crossborder.procurement.domain.enums.CustomerStatus;
import com.crossborder.procurement.domain.enums.UserRole;
import com.crossborder.procurement.repo.AppUserRepository;
import com.crossborder.procurement.repo.CustomerRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.security.JwtService;
import com.crossborder.procurement.web.dto.AuthDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AppUserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    @Transactional
    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest request) {
        AppUser user = userRepository.findByUsernameIgnoreCase(request.username().trim())
                .orElseThrow(() -> ApiException.unauthorized("用户名或密码错误"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("用户名或密码错误");
        }
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw ApiException.forbidden("账号已停用，请联系平台管理员");
        }
        Customer customer = user.getCustomerId() == null ? null
                : customerRepository.findById(user.getCustomerId()).orElse(null);
        if (customer != null && customer.getStatus() != CustomerStatus.ACTIVE) {
            throw ApiException.forbidden("客户主体已停用，请联系平台管理员");
        }
        user.setLastLoginAt(Instant.now());
        userRepository.save(user);
        auditService.logAs(user.getId(), user.getDisplayName(), "LOGIN", "USER", user.getId(), null, null);
        return response(user, customer);
    }

    @Transactional
    public AuthDtos.LoginResponse register(AuthDtos.RegisterRequest request) {
        String username = request.username().trim();
        if (userRepository.findByUsernameIgnoreCase(username).isPresent()) {
            throw ApiException.conflict("USERNAME_TAKEN", "用户名已被注册，请换一个");
        }
        String country = request.country().trim().toUpperCase(Locale.ROOT);
        String prefix = country.length() > 4 ? country.substring(0, 2) : country;
        String code;
        do {
            code = prefix + "-" + UUID.randomUUID().toString()
                    .substring(0, 6).toUpperCase(Locale.ROOT);
        } while (customerRepository.findByCode(code).isPresent());

        Customer customer = new Customer();
        customer.setCode(code);
        customer.setName(request.companyName().trim());
        customer.setContactName(request.contactName().trim());
        customer.setContactChannel(blankToNull(request.contactChannel()));
        customer.setCountry(country);
        customer.setSegment(CustomerSegment.SMALL_B);
        customer.setTimezone(blankToNull(request.timezone()) == null
                ? "Europe/Istanbul" : request.timezone().trim());
        customer.setStatus(CustomerStatus.ACTIVE);
        customer = customerRepository.save(customer);

        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.contactName().trim());
        user.setRole(UserRole.CUSTOMER);
        user.setCustomerId(customer.getId());
        user.setStatus(AccountStatus.ACTIVE);
        user = userRepository.save(user);

        auditService.logAs(user.getId(), user.getDisplayName(), "REGISTER", "CUSTOMER",
                customer.getId(), null, null);
        return response(user, customer);
    }

    private AuthDtos.LoginResponse response(AppUser user, Customer customer) {
        String token = jwtService.issue(user);
        return new AuthDtos.LoginResponse(token, "Bearer", jwtService.ttlSeconds(),
                toView(user), customer == null ? null : toView(customer));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public AuthDtos.MeResponse me(AuthUser authUser) {
        AppUser user = userRepository.findById(authUser.id())
                .orElseThrow(() -> ApiException.unauthorized("账号不存在"));
        Customer customer = user.getCustomerId() == null ? null
                : customerRepository.findById(user.getCustomerId()).orElse(null);
        return new AuthDtos.MeResponse(toView(user), customer == null ? null : toView(customer));
    }

    @Transactional
    public AuthDtos.MeResponse updateProfile(AuthUser authUser,
                                             AuthDtos.UpdateProfileRequest request) {
        AppUser user = userRepository.findById(authUser.id())
                .orElseThrow(() -> ApiException.unauthorized("账号不存在"));
        String username = request.username().trim();
        userRepository.findByUsernameIgnoreCase(username).ifPresent(existing -> {
            if (!existing.getId().equals(user.getId())) {
                throw ApiException.conflict("USERNAME_TAKEN", "用户名已被注册，请换一个");
            }
        });
        String nickname = request.nickname().trim();
        String country = request.country().trim().toUpperCase(Locale.ROOT);
        user.setUsername(username);
        user.setDisplayName(nickname);
        userRepository.save(user);

        Customer customer = user.getCustomerId() == null ? null
                : customerRepository.findById(user.getCustomerId()).orElse(null);
        if (customer != null) {
            customer.setContactName(nickname);
            customer.setName(request.companyName().trim());
            customer.setCountry(country);
            customerRepository.save(customer);
        }
        auditService.logAs(user.getId(), user.getDisplayName(), "UPDATE_PROFILE", "CUSTOMER",
                customer == null ? null : customer.getId(), null, null);
        return new AuthDtos.MeResponse(toView(user), customer == null ? null : toView(customer));
    }

    public AuthDtos.UserView toView(AppUser user) {
        return new AuthDtos.UserView(user.getId(), user.getUsername(), user.getDisplayName(),
                user.getRole().name(), user.getCustomerId(), user.getStatus().name());
    }

    public AuthDtos.CustomerView toView(Customer customer) {
        return new AuthDtos.CustomerView(customer.getId(), customer.getCode(), customer.getName(),
                customer.getContactName(), customer.getContactChannel(), customer.getCountry(),
                customer.getSegment().name(), customer.getTimezone(), customer.getStatus().name());
    }
}

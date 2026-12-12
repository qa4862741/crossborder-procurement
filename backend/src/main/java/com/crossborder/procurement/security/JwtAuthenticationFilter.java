package com.crossborder.procurement.security;

import com.crossborder.procurement.domain.AppUser;
import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.enums.AccountStatus;
import com.crossborder.procurement.domain.enums.CustomerStatus;
import com.crossborder.procurement.repo.AppUserRepository;
import com.crossborder.procurement.repo.CustomerRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AppUserRepository userRepository;
    private final CustomerRepository customerRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            try {
                Long userId = jwtService.parseUserId(token);
                AppUser user = userRepository.findById(userId).orElse(null);
                if (user != null && user.getStatus() == AccountStatus.ACTIVE
                        && customerIsActive(user)
                        && SecurityContextHolder.getContext().getAuthentication() == null) {
                    AuthUser principal = new AuthUser(user.getId(), user.getUsername(),
                            user.getDisplayName(), user.getRole(), user.getCustomerId());
                    var authentication = new UsernamePasswordAuthenticationToken(
                            principal, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException | IllegalArgumentException ex) {
                log.debug("Invalid JWT: {}", ex.getMessage());
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean customerIsActive(AppUser user) {
        if (user.getCustomerId() == null) {
            return true;
        }
        Customer customer = customerRepository.findById(user.getCustomerId()).orElse(null);
        return customer != null && customer.getStatus() == CustomerStatus.ACTIVE;
    }
}

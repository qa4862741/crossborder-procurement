package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.AppUser;
import com.crossborder.procurement.domain.enums.AccountStatus;
import com.crossborder.procurement.domain.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);

    Optional<AppUser> findByUsernameIgnoreCase(String username);

    List<AppUser> findByRoleInAndStatus(List<UserRole> roles, AccountStatus status);

    List<AppUser> findByCustomerIdOrderByIdAsc(Long customerId);

    List<AppUser> findAllByOrderByIdDesc();
}

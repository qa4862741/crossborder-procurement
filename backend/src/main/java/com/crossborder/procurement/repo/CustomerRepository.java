package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.enums.CustomerStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByCode(String code);

    List<Customer> findAllByOrderByIdDesc();

    long countByStatus(CustomerStatus status);
}

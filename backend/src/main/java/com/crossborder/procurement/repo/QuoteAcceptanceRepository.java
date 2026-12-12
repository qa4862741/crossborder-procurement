package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.QuoteAcceptance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuoteAcceptanceRepository extends JpaRepository<QuoteAcceptance, Long> {

    Optional<QuoteAcceptance> findByQuoteVersionId(Long quoteVersionId);

    Optional<QuoteAcceptance> findByDemandId(Long demandId);

    List<QuoteAcceptance> findByCustomerIdOrderByIdDesc(Long customerId);
}

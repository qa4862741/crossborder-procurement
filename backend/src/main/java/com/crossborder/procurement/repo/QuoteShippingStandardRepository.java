package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.QuoteShippingStandard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface QuoteShippingStandardRepository extends JpaRepository<QuoteShippingStandard, Long> {

    Optional<QuoteShippingStandard> findByQuoteId(Long quoteId);
}

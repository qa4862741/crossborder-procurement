package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.QuoteFee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuoteFeeRepository extends JpaRepository<QuoteFee, Long> {

    List<QuoteFee> findByQuoteVersionIdOrderBySortOrderAscIdAsc(Long quoteVersionId);

    void deleteByQuoteVersionId(Long quoteVersionId);
}

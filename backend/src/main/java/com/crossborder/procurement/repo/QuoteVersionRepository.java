package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.QuoteVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuoteVersionRepository extends JpaRepository<QuoteVersion, Long> {

    List<QuoteVersion> findByQuoteIdOrderByVersionNoDesc(Long quoteId);

    Optional<QuoteVersion> findByQuoteIdAndVersionNo(Long quoteId, Integer versionNo);

    Optional<QuoteVersion> findFirstByQuoteIdOrderByVersionNoDesc(Long quoteId);
}

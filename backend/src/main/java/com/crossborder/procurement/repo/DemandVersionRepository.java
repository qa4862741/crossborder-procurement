package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.DemandVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DemandVersionRepository extends JpaRepository<DemandVersion, Long> {

    List<DemandVersion> findByDemandIdOrderByVersionNoDesc(Long demandId);

    Optional<DemandVersion> findByDemandIdAndVersionNo(Long demandId, Integer versionNo);

    Optional<DemandVersion> findFirstByDemandIdOrderByVersionNoDesc(Long demandId);
}

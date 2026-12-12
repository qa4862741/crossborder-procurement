package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.DemandMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DemandMessageRepository extends JpaRepository<DemandMessage, Long> {

    List<DemandMessage> findByDemandIdOrderByCreatedAtAsc(Long demandId);

    List<DemandMessage> findByDemandIdAndInternalOnlyFalseOrderByCreatedAtAsc(Long demandId);
}

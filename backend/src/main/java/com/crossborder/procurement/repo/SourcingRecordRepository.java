package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.SourcingRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SourcingRecordRepository extends JpaRepository<SourcingRecord, Long> {

    Optional<SourcingRecord> findByDemandId(Long demandId);
}

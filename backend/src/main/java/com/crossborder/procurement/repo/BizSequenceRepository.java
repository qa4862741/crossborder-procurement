package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.BizSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BizSequenceRepository extends JpaRepository<BizSequence, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from BizSequence b where b.name = :name")
    Optional<BizSequence> findForUpdate(@Param("name") String name);
}

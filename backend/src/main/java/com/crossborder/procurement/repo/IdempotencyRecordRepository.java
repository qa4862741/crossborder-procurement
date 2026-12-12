package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.IdempotencyRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByUserIdAndScopeAndIdemKey(Long userId, String scope, String idemKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select r from IdempotencyRecord r
            where r.userId = :userId and r.scope = :scope and r.idemKey = :idemKey
            """)
    Optional<IdempotencyRecord> findForUpdate(@Param("userId") Long userId,
                                              @Param("scope") String scope,
                                              @Param("idemKey") String idemKey);
}

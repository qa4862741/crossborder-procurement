package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.enums.DemandStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DemandRepository extends JpaRepository<Demand, Long> {

    Page<Demand> findByCustomerIdOrderByIdDesc(Long customerId, Pageable pageable);

    Page<Demand> findByCustomerIdAndStatusOrderByIdDesc(Long customerId, DemandStatus status, Pageable pageable);

    Optional<Demand> findByIdAndCustomerId(Long id, Long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Demand d where d.id = :id")
    Optional<Demand> findByIdForUpdate(@Param("id") Long id);

    List<Demand> findByCustomerIdOrderByIdDesc(Long customerId);

    long countByStatus(DemandStatus status);

    long countByStatusIn(Collection<DemandStatus> statuses);

    @Query("""
            select d from Demand d
            where (:status is null or d.status = :status)
              and (:q is null or lower(d.demandNo) like lower(concat('%', cast(:q as string), '%')))
            order by d.id desc
            """)
    Page<Demand> search(@Param("status") DemandStatus status, @Param("q") String q, Pageable pageable);

    @Query("""
            select d from Demand d
            where d.status in :statuses
              and not exists (select q from Quote q where q.demandId = d.id and q.status <> com.crossborder.procurement.domain.enums.QuoteStatus.DRAFT)
            order by d.updatedAt asc
            """)
    List<Demand> findAwaitingQuote(@Param("statuses") Collection<DemandStatus> statuses);
}

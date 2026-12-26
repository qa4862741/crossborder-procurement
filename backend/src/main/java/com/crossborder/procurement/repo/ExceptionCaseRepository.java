package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.ExceptionCase;
import com.crossborder.procurement.domain.enums.ExceptionStatus;
import com.crossborder.procurement.domain.enums.ExceptionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ExceptionCaseRepository extends JpaRepository<ExceptionCase, Long> {

    Page<ExceptionCase> findByCustomerIdOrderByIdDesc(Long customerId, Pageable pageable);

    List<ExceptionCase> findByFollowUpIdOrderByIdDesc(Long followUpId);

    long countByStatus(ExceptionStatus status);

    @Query("""
            select e from ExceptionCase e
            where (:status is null or e.status = :status)
              and (:type is null or e.type = :type)
              and (:q is null or lower(e.caseNo) like lower(concat('%', cast(:q as string), '%')))
            order by e.id desc
            """)
    Page<ExceptionCase> search(@Param("status") ExceptionStatus status,
                               @Param("type") ExceptionType type,
                               @Param("q") String q,
                               Pageable pageable);
}

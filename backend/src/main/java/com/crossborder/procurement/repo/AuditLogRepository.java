package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            select a from AuditLog a
            where (:objectType is null or a.objectType = :objectType)
              and (:objectId is null or a.objectId = :objectId)
              and (:action is null or a.action = :action)
            order by a.id desc
            """)
    Page<AuditLog> search(@Param("objectType") String objectType,
                          @Param("objectId") Long objectId,
                          @Param("action") String action,
                          Pageable pageable);
}

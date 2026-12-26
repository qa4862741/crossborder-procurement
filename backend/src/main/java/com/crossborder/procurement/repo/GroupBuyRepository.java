package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.GroupBuy;
import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.GroupScope;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface GroupBuyRepository extends JpaRepository<GroupBuy, Long> {

    Page<GroupBuy> findByStatusInOrderByIdDesc(Collection<GroupBuyStatus> statuses, Pageable pageable);

    Page<GroupBuy> findByStatusInAndScopeOrderByIdDesc(Collection<GroupBuyStatus> statuses, GroupScope scope,
                                                       Pageable pageable);

    Page<GroupBuy> findByStatusInAndTitleContainingIgnoreCaseOrderByIdDesc(
            Collection<GroupBuyStatus> statuses, String title, Pageable pageable);

    List<GroupBuy> findByStatusAndDeadlineAtLessThanEqual(GroupBuyStatus status, Instant now);

    long countByStatus(GroupBuyStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from GroupBuy g where g.id = :id")
    Optional<GroupBuy> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select g from GroupBuy g
            where (:status is null or g.status = :status)
              and (:scope is null or g.scope = :scope)
              and (:q is null or lower(g.title) like lower(concat('%', cast(:q as string), '%'))
                   or lower(g.groupNo) like lower(concat('%', cast(:q as string), '%')))
            order by g.id desc
            """)
    Page<GroupBuy> search(@Param("status") GroupBuyStatus status, @Param("scope") GroupScope scope,
                          @Param("q") String q, Pageable pageable);
}

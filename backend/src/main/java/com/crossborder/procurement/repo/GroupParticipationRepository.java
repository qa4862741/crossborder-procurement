package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.GroupParticipation;
import com.crossborder.procurement.domain.enums.ParticipationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface GroupParticipationRepository extends JpaRepository<GroupParticipation, Long> {

    Optional<GroupParticipation> findByGroupBuyIdAndCustomerId(Long groupBuyId, Long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from GroupParticipation p
            where p.groupBuyId = :groupBuyId and p.customerId = :customerId
            """)
    Optional<GroupParticipation> findByGroupAndCustomerForUpdate(@Param("groupBuyId") Long groupBuyId,
                                                                 @Param("customerId") Long customerId);

    List<GroupParticipation> findByGroupBuyIdOrderByIdAsc(Long groupBuyId);

    List<GroupParticipation> findByGroupBuyIdAndStatusOrderByIdAsc(Long groupBuyId, ParticipationStatus status);

    List<GroupParticipation> findByCustomerIdOrderByIdDesc(Long customerId);

    List<GroupParticipation> findByDemandIdOrderByIdDesc(Long demandId);

    long countByGroupBuyIdAndStatus(Long groupBuyId, ParticipationStatus status);

    @Query("""
            select coalesce(sum(p.quantity), 0) from GroupParticipation p
            where p.groupBuyId = :groupBuyId and p.status = com.crossborder.procurement.domain.enums.ParticipationStatus.ACTIVE
            """)
    BigDecimal sumActiveQuantity(@Param("groupBuyId") Long groupBuyId);

    @Query("""
            select p from GroupParticipation p
            where p.groupBuyId = :groupBuyId
              and p.status in (com.crossborder.procurement.domain.enums.ParticipationStatus.WITHDRAWN_AFTER_FREEZE)
            """)
    List<GroupParticipation> findPostFreezeWithdrawals(@Param("groupBuyId") Long groupBuyId);
}

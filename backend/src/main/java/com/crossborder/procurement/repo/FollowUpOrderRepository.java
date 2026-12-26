package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.FollowUpOrder;
import com.crossborder.procurement.domain.enums.FollowUpSource;
import com.crossborder.procurement.domain.enums.FollowUpStage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FollowUpOrderRepository extends JpaRepository<FollowUpOrder, Long> {

    Page<FollowUpOrder> findByCustomerIdOrderByIdDesc(Long customerId, Pageable pageable);

    Optional<FollowUpOrder> findByIdAndCustomerId(Long id, Long customerId);

    Optional<FollowUpOrder> findBySourceTypeAndSourceId(FollowUpSource sourceType, Long sourceId);

    List<FollowUpOrder> findByGroupBuyIdOrderByIdAsc(Long groupBuyId);

    List<FollowUpOrder> findByCustomerIdOrderByIdDesc(Long customerId);

    long countByStage(FollowUpStage stage);

    @Query("""
            select f from FollowUpOrder f
            where (:stage is null or f.stage = :stage)
              and (:q is null or lower(f.orderNo) like lower(concat('%', cast(:q as string), '%')))
            order by f.id desc
            """)
    Page<FollowUpOrder> search(@Param("stage") FollowUpStage stage, @Param("q") String q, Pageable pageable);
}

package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.FollowUpEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FollowUpEventRepository extends JpaRepository<FollowUpEvent, Long> {

    List<FollowUpEvent> findByFollowUpIdOrderByCreatedAtAscIdAsc(Long followUpId);
}

package com.company.acquisition.repository;

import com.company.acquisition.domain.funnel.FunnelEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FunnelEventRepository extends JpaRepository<FunnelEvent, Long> {

    List<FunnelEvent> findAllByUserIdOrderByEventTimeAsc(String userId);
}

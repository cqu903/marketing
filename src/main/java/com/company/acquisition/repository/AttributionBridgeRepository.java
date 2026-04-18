package com.company.acquisition.repository;

import com.company.acquisition.domain.acquisition.AttributionBridge;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AttributionBridgeRepository extends JpaRepository<AttributionBridge, Long> {

    List<AttributionBridge> findAllByLoanIdOrderByResolvedAtAsc(String loanId);
}

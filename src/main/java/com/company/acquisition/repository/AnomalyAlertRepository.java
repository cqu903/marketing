package com.company.acquisition.repository;

import com.company.acquisition.domain.alerts.AnomalyAlert;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AnomalyAlertRepository extends JpaRepository<AnomalyAlert, Long> {

    List<AnomalyAlert> findAllByStatusOrderByDetectedAtDesc(String status);
}

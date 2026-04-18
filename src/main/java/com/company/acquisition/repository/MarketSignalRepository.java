package com.company.acquisition.repository;

import com.company.acquisition.domain.signals.MarketSignal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MarketSignalRepository extends JpaRepository<MarketSignal, Long> {

    List<MarketSignal> findAllBySignalDateOrderByIdAsc(LocalDate signalDate);
}

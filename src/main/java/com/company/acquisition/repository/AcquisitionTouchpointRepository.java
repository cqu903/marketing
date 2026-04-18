package com.company.acquisition.repository;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AcquisitionTouchpointRepository extends JpaRepository<AcquisitionTouchpoint, Long> {

    List<AcquisitionTouchpoint> findByChannelAndTouchTimeBetween(
            String channel,
            OffsetDateTime start,
            OffsetDateTime end
    );
}

package com.company.acquisition.repository;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AcquisitionTouchpointRepository extends JpaRepository<AcquisitionTouchpoint, Long> {

    List<AcquisitionTouchpoint> findByChannelAndTouchTimeBetween(
            String channel,
            OffsetDateTime start,
            OffsetDateTime end
    );

    @Query("select t.ingestionFingerprint from AcquisitionTouchpoint t where t.ingestionFingerprint in :fingerprints")
    Set<String> findExistingIngestionFingerprints(@Param("fingerprints") Set<String> fingerprints);
}

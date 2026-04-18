package com.company.acquisition.repository;

import com.company.acquisition.domain.recommendations.Recommendation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RecommendationRepository extends JpaRepository<Recommendation, Long> {

    List<Recommendation> findAllByOrderByRecommendationDateDescIdDesc();

    Page<Recommendation> findAllByStatus(String status, Pageable pageable);

    Optional<Recommendation> findByExternalRecommendationId(String externalRecommendationId);
}

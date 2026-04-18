package com.company.acquisition.repository;

import com.company.acquisition.domain.recommendations.RecommendationFeedback;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RecommendationFeedbackRepository extends JpaRepository<RecommendationFeedback, Long> {

    List<RecommendationFeedback> findAllByRecommendationIdOrderByReviewedAtDesc(Long recommendationId);
}

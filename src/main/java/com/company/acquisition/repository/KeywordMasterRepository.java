package com.company.acquisition.repository;

import com.company.acquisition.domain.signals.KeywordMaster;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface KeywordMasterRepository extends JpaRepository<KeywordMaster, Long> {

    Optional<KeywordMaster> findByKeywordId(String keywordId);

    Optional<KeywordMaster> findByNormalizedKeyword(String normalizedKeyword);
}

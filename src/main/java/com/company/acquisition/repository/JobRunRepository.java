package com.company.acquisition.repository;

import com.company.acquisition.domain.ops.JobRun;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface JobRunRepository extends JpaRepository<JobRun, Long> {

    List<JobRun> findTop10ByOrderByFinishedAtDesc();
}

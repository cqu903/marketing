package com.company.acquisition.service;

import com.company.acquisition.domain.ops.JobRun;
import com.company.acquisition.repository.JobRunRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class JobRunService {

    private final JobRunRepository jobRunRepository;
    private final ObjectMapper objectMapper;

    public JobRunService(JobRunRepository jobRunRepository, ObjectMapper objectMapper) {
        this.jobRunRepository = jobRunRepository;
        this.objectMapper = objectMapper;
    }

    public void recordSuccess(String jobName, long processedCount, Map<String, Object> details) {
        record(jobName, "success", processedCount, details);
    }

    public void recordFailure(String jobName, Map<String, Object> details) {
        record(jobName, "failure", 0, details);
    }

    private void record(String jobName, String status, long processedCount, Map<String, Object> details) {
        JobRun jobRun = new JobRun();
        jobRun.setJobName(jobName);
        jobRun.setStatus(status);
        jobRun.setProcessedCount(processedCount);
        jobRun.setDetailsJson(writeJson(details));
        jobRun.setStartedAt(OffsetDateTime.now());
        jobRun.setFinishedAt(OffsetDateTime.now());
        jobRunRepository.save(jobRun);
    }

    private String writeJson(Map<String, Object> details) {
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize job run details", exception);
        }
    }
}

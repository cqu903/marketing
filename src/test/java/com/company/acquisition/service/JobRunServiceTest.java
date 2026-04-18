package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.verify;

import com.company.acquisition.domain.ops.JobRun;
import com.company.acquisition.repository.JobRunRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class JobRunServiceTest {

    @Test
    void recordSuccessPersistsStructuredRunMetadata() {
        JobRunRepository repository = Mockito.mock(JobRunRepository.class);
        JobRunService service = new JobRunService(repository, new ObjectMapper());

        service.recordSuccess("build-signals", 2, Map.of("snapshotSize", 2));

        ArgumentCaptor<JobRun> captor = forClass(JobRun.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getJobName()).isEqualTo("build-signals");
        assertThat(captor.getValue().getStatus()).isEqualTo("success");
        assertThat(captor.getValue().getProcessedCount()).isEqualTo(2);
        assertThat(captor.getValue().getDetailsJson()).contains("snapshotSize");
    }
}

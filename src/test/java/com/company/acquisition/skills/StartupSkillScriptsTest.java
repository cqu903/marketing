package com.company.acquisition.skills;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class StartupSkillScriptsTest {

    private static final Path REPO_ROOT = Path.of("").toAbsolutePath();

    @Test
    void statusScriptReportsStoppedWhenBackendIsNotRunning() throws Exception {
        ProcessResult result = run("bash", ".agents/skills/startup/scripts/status_project.sh");

        assertThat(result.exitCode()).isEqualTo(0);
        assertThat(result.stdout()).contains("BACKEND_STATUS=stopped");
        assertThat(result.stdout()).contains("FRONTEND_STATUS=not_present");
    }

    @Test
    void stopScriptSucceedsWhenBackendIsAlreadyStopped() throws Exception {
        ProcessResult result = run("bash", ".agents/skills/startup/scripts/stop_project.sh");

        assertThat(result.exitCode()).isEqualTo(0);
        assertThat(result.stdout()).contains("BACKEND_STATUS=stopped");
    }

    private ProcessResult run(String... command) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(command)
                .directory(REPO_ROOT.toFile())
                .redirectErrorStream(true)
                .start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = process.waitFor();
        return new ProcessResult(exitCode, output);
    }

    private record ProcessResult(int exitCode, String stdout) {
    }
}

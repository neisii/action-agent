package com.agent.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Utility for running OS processes with a configurable timeout.
 * Captures stdout and stderr separately.
 */
@Slf4j
@Component
public class ProcessRunner {

    @Value("${agent.process-timeout-seconds:30}")
    private int timeoutSeconds;

    public record Result(int exitCode, String stdout, String stderr) {
        public boolean success() { return exitCode == 0; }
    }

    public Result run(List<String> command, String workingDir) {
        log.debug("Executing: {} in {}", command, workingDir);
        try {
            ProcessBuilder pb = new ProcessBuilder(command)
                    .directory(new File(workingDir))
                    .redirectErrorStream(false);

            // Inherit PATH so tools like git/cargo/flutter are found
            pb.environment().put("PATH",
                    System.getenv("PATH") + ":/usr/local/bin:/opt/homebrew/bin");

            Process process = pb.start();

            String stdout = new String(process.getInputStream().readAllBytes());
            String stderr = new String(process.getErrorStream().readAllBytes());

            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return new Result(-1, stdout, "TIMEOUT: Process exceeded " + timeoutSeconds + "s limit");
            }

            return new Result(process.exitValue(), stdout.trim(), stderr.trim());

        } catch (IOException e) {
            String cmd = command.isEmpty() ? "(empty)" : command.get(0);
            String msg = "Command not found or not executable: " + cmd + " — " + e.getMessage();
            log.warn(msg);
            return new Result(-1, "", msg);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(-1, "", "Process interrupted");
        }
    }
}

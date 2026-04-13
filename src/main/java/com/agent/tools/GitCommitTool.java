package com.agent.tools;

import com.agent.model.openai.FunctionDefinition;
import com.agent.model.openai.ToolDefinition;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.List;
import java.util.Map;

/**
 * Tool: git_commit
 *
 * Stages all changes (git add -A) and creates a commit with the given message.
 *
 * Input schema:
 *   {
 *     "path":    "/path/to/repo",
 *     "message": "Initial commit"
 *   }
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GitCommitTool implements AgentTool {

    private final ObjectMapper objectMapper;
    private final ProcessRunner processRunner;

    @Override
    public String name() {
        return "git_commit";
    }

    @Override
    public ToolDefinition definition() {
        return ToolDefinition.ofFunction(FunctionDefinition.builder()
                .name(name())
                .description("Stage all changes (git add -A) and create a Git commit with the provided message.")
                .parameters(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "path", Map.of(
                                        "type", "string",
                                        "description", "Absolute path to the Git repository"
                                ),
                                "message", Map.of(
                                        "type", "string",
                                        "description", "Commit message"
                                )
                        ),
                        "required", List.of("path", "message")
                ))
                .build());
    }

    @Override
    public String execute(String jsonArguments, String workingDir) {
        try {
            JsonNode args = objectMapper.readTree(jsonArguments);
            String path = args.path("path").asText(workingDir);
            String message = args.path("message").asText("Initial commit");

            File dir = new File(path);
            if (!dir.isAbsolute()) {
                dir = new File(workingDir, path);
            }
            String repoPath = dir.getAbsolutePath();

            // Configure a minimal git identity if not already set (prevents error in bare envs)
            processRunner.run(List.of("git", "config", "user.email", "agent@local"), repoPath);
            processRunner.run(List.of("git", "config", "user.name", "Agent"), repoPath);

            ProcessRunner.Result addResult = processRunner.run(List.of("git", "add", "-A"), repoPath);
            if (addResult.exitCode() != 0) {
                return "ERROR: git add failed: " + addResult.stderr();
            }

            ProcessRunner.Result commitResult = processRunner.run(
                    List.of("git", "commit", "-m", message),
                    repoPath
            );

            if (commitResult.exitCode() == 0) {
                log.info("git commit succeeded at {}", repoPath);
                return "Commit created at " + repoPath + "\n" + commitResult.stdout();
            }
            return "ERROR: git commit failed (exit " + commitResult.exitCode() + "): " + commitResult.stderr();

        } catch (Exception e) {
            log.error("git_commit failed", e);
            return "ERROR: " + e.getMessage();
        }
    }
}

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
 * Tool: git_init
 *
 * Initialises a new Git repository at the given path.
 * Creates the directory if it does not exist.
 *
 * Input schema:
 *   { "path": "/absolute/or/relative/path" }
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GitInitTool implements AgentTool {

    private final ObjectMapper objectMapper;
    private final ProcessRunner processRunner;

    @Override
    public String name() {
        return "git_init";
    }

    @Override
    public ToolDefinition definition() {
        return ToolDefinition.ofFunction(FunctionDefinition.builder()
                .name(name())
                .description("Initialise a new Git repository at the specified path. Creates the directory if it does not exist.")
                .parameters(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "path", Map.of(
                                        "type", "string",
                                        "description", "Absolute or relative filesystem path where the Git repo should be initialised"
                                )
                        ),
                        "required", List.of("path")
                ))
                .build());
    }

    @Override
    public String execute(String jsonArguments, String workingDir) {
        try {
            JsonNode args = objectMapper.readTree(jsonArguments);
            String path = args.path("path").asText(workingDir);

            File dir = new File(path);
            if (!dir.isAbsolute()) {
                dir = new File(workingDir, path);
            }

            if (!dir.exists() && !dir.mkdirs()) {
                return "ERROR: Could not create directory: " + dir.getAbsolutePath();
            }

            ProcessRunner.Result result = processRunner.run(
                    List.of("git", "init"),
                    dir.getAbsolutePath()
            );

            if (result.exitCode() == 0) {
                log.info("git init succeeded at {}", dir.getAbsolutePath());
                return "Git repository initialised at " + dir.getAbsolutePath() + "\n" + result.stdout();
            }
            return "ERROR: git init failed (exit " + result.exitCode() + "): " + result.stderr();

        } catch (Exception e) {
            log.error("git_init failed", e);
            return "ERROR: " + e.getMessage();
        }
    }
}

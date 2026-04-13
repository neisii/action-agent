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
 * Tool: run_shell_command
 *
 * Executes an arbitrary shell command via /bin/sh -c in a given working directory.
 * NOTE: Sanitise or restrict in production — this executes arbitrary OS commands.
 *
 * Input schema:
 *   {
 *     "command":    "ls -la",
 *     "workingDir": "/path/to/dir"
 *   }
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RunShellCommandTool implements AgentTool {

    private final ObjectMapper objectMapper;
    private final ProcessRunner processRunner;

    @Override
    public String name() {
        return "run_shell_command";
    }

    @Override
    public ToolDefinition definition() {
        return ToolDefinition.ofFunction(FunctionDefinition.builder()
                .name(name())
                .description("Run an arbitrary shell command in a specified working directory. " +
                             "Use for tasks not covered by the other tools (e.g. file creation, directory listing, build commands).")
                .parameters(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "command", Map.of(
                                        "type", "string",
                                        "description", "The shell command to execute"
                                ),
                                "workingDir", Map.of(
                                        "type", "string",
                                        "description", "Working directory in which to run the command (optional, defaults to agent workspace)"
                                )
                        ),
                        "required", List.of("command")
                ))
                .build());
    }

    @Override
    public String execute(String jsonArguments, String workingDir) {
        try {
            JsonNode args = objectMapper.readTree(jsonArguments);
            String command = args.path("command").asText();
            String dir = args.path("workingDir").asText(workingDir);

            File dirFile = new File(dir);
            if (!dirFile.isAbsolute()) {
                dirFile = new File(workingDir, dir);
            }

            log.info("run_shell_command: [{}] in {}", command, dirFile.getAbsolutePath());

            // Execute via /bin/sh so pipes, redirects, etc. work
            ProcessRunner.Result result = processRunner.run(
                    List.of("/bin/sh", "-c", command),
                    dirFile.getAbsolutePath()
            );

            StringBuilder sb = new StringBuilder();
            if (!result.stdout().isBlank()) sb.append(result.stdout());
            if (!result.stderr().isBlank()) sb.append("\nSTDERR: ").append(result.stderr());
            if (sb.isEmpty()) sb.append("(no output)");

            if (result.exitCode() != 0) {
                sb.insert(0, "Command exited with code " + result.exitCode() + "\n");
            }
            return sb.toString();

        } catch (Exception e) {
            log.error("run_shell_command failed", e);
            return "ERROR: " + e.getMessage();
        }
    }
}

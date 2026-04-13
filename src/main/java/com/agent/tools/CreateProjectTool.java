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
 * Tool: create_project
 *
 * Scaffolds a new project using the language-appropriate toolchain.
 *   rust   → cargo new <projectName>
 *   java   → gradle init --type java-application
 *   flutter→ flutter create <projectName>
 *
 * Input schema:
 *   {
 *     "projectName": "my-app",
 *     "language":    "rust" | "java" | "flutter",
 *     "parentDir":   "/optional/parent/dir"  (defaults to workingDir)
 *   }
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CreateProjectTool implements AgentTool {

    private final ObjectMapper objectMapper;
    private final ProcessRunner processRunner;

    @Override
    public String name() {
        return "create_project";
    }

    @Override
    public ToolDefinition definition() {
        return ToolDefinition.ofFunction(FunctionDefinition.builder()
                .name(name())
                .description("Scaffold a new project for the specified language (rust, java, flutter). " +
                             "Uses the language's native toolchain (cargo, gradle, flutter).")
                .parameters(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectName", Map.of(
                                        "type", "string",
                                        "description", "Name of the project to create"
                                ),
                                "language", Map.of(
                                        "type", "string",
                                        "enum", List.of("rust", "java", "flutter"),
                                        "description", "Programming language / toolchain to use"
                                ),
                                "parentDir", Map.of(
                                        "type", "string",
                                        "description", "Parent directory where the project folder will be created (optional)"
                                )
                        ),
                        "required", List.of("projectName", "language")
                ))
                .build());
    }

    @Override
    public String execute(String jsonArguments, String workingDir) {
        try {
            JsonNode args = objectMapper.readTree(jsonArguments);
            String projectName = args.path("projectName").asText();
            String language = args.path("language").asText().toLowerCase();
            String parentDir = args.path("parentDir").isMissingNode()
                    ? workingDir
                    : args.path("parentDir").asText(workingDir);

            File parent = new File(parentDir);
            if (!parent.isAbsolute()) {
                parent = new File(workingDir, parentDir);
            }
            if (!parent.exists() && !parent.mkdirs()) {
                return "ERROR: Could not create parent directory: " + parent.getAbsolutePath();
            }

            List<String> command = switch (language) {
                case "rust"    -> List.of("cargo", "new", projectName);
                case "java"    -> List.of("gradle", "init",
                                          "--type", "java-application",
                                          "--project-name", projectName,
                                          "--dsl", "groovy",
                                          "--test-framework", "junit-jupiter",
                                          "--package", "com." + projectName.replace("-", ""),
                                          "--no-incubating");
                case "flutter" -> List.of("flutter", "create", projectName);
                default        -> throw new IllegalArgumentException("Unsupported language: " + language);
            };

            ProcessRunner.Result result = processRunner.run(command, parent.getAbsolutePath());

            String projectPath = new File(parent, projectName).getAbsolutePath();
            if (result.exitCode() == 0) {
                log.info("create_project ({}) succeeded at {}", language, projectPath);
                return "Project '" + projectName + "' (" + language + ") created at " + projectPath
                        + "\n" + result.stdout();
            }
            return "ERROR: project creation failed (exit " + result.exitCode() + "): " + result.stderr();

        } catch (Exception e) {
            log.error("create_project failed", e);
            return "ERROR: " + e.getMessage();
        }
    }
}

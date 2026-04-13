package com.agent.service;

import com.agent.model.ToolExecutionRecord;
import com.agent.model.openai.ToolCall;
import com.agent.tools.AgentTool;
import com.agent.model.openai.ToolDefinition;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Routes LLM tool_call requests to the correct AgentTool implementation.
 *
 * All beans implementing AgentTool are auto-discovered via Spring DI;
 * no manual registration is needed when adding a new tool.
 */
@Slf4j
@Component
public class ToolDispatcher {

    private final Map<String, AgentTool> tools;

    public ToolDispatcher(List<AgentTool> toolList) {
        this.tools = toolList.stream()
                .collect(Collectors.toMap(AgentTool::name, Function.identity()));
    }

    @PostConstruct
    void logRegistered() {
        log.info("Registered tools: {}", tools.keySet());
    }

    /** All tool definitions to pass to the LLM on each request. */
    public List<ToolDefinition> allDefinitions() {
        return tools.values().stream()
                .map(AgentTool::definition)
                .toList();
    }

    /**
     * Execute a single tool call and return an execution record.
     * Never throws — errors are captured in the record.
     */
    public ToolExecutionRecord dispatch(ToolCall toolCall, String workingDir) {
        String toolName = toolCall.getFunction().getName();
        String arguments = toolCall.getFunction().getArguments();

        log.info("Dispatching tool: {} args: {}", toolName, arguments);

        AgentTool tool = tools.get(toolName);
        if (tool == null) {
            String error = "Unknown tool: " + toolName;
            log.warn(error);
            return ToolExecutionRecord.builder()
                    .toolCallId(toolCall.getId())
                    .toolName(toolName)
                    .arguments(arguments)
                    .success(false)
                    .error(error)
                    .output(error)
                    .build();
        }

        try {
            String output = tool.execute(arguments, workingDir);
            boolean success = !output.startsWith("ERROR:");
            log.info("Tool {} result (success={}): {}", toolName, success,
                    output.length() > 200 ? output.substring(0, 200) + "..." : output);
            return ToolExecutionRecord.builder()
                    .toolCallId(toolCall.getId())
                    .toolName(toolName)
                    .arguments(arguments)
                    .success(success)
                    .output(output)
                    .build();
        } catch (Exception e) {
            log.error("Tool {} threw exception", toolName, e);
            String error = "Exception in " + toolName + ": " + e.getMessage();
            return ToolExecutionRecord.builder()
                    .toolCallId(toolCall.getId())
                    .toolName(toolName)
                    .arguments(arguments)
                    .success(false)
                    .error(e.getMessage())
                    .output(error)
                    .build();
        }
    }
}

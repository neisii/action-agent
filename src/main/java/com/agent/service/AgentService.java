package com.agent.service;

import com.agent.model.AgentRequest;
import com.agent.model.AgentResponse;
import com.agent.model.ToolExecutionRecord;
import com.agent.model.openai.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Core agent loop.
 *
 * Flow:
 *   1. Build initial messages (system prompt + user input)
 *   2. Call GPT-o4-mini with all tool definitions
 *   3. If finish_reason == "tool_calls":
 *        a. Execute each tool call via ToolDispatcher
 *        b. Append assistant message + tool result messages
 *        c. Loop back to step 2 (up to maxIterations times)
 *   4. When finish_reason == "stop", return final text response
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {

    private final OpenAIClient openAIClient;
    private final ToolDispatcher toolDispatcher;

    @Value("${agent.default-working-dir:/tmp/agent-workspace}")
    private String defaultWorkingDir;

    @Value("${agent.max-tool-iterations:5}")
    private int maxToolIterations;

    private static final String SYSTEM_PROMPT = """
            You are an Action-Oriented Agent that helps developers automate software project tasks.
            You have access to tools for git operations, project scaffolding, and shell command execution.

            When the user describes a task:
            1. Break it into discrete tool calls.
            2. Execute them in the correct order (e.g. create project before git init).
            3. After all tools complete, summarise what was done.

            Always use absolute paths. Default workspace: /tmp/agent-workspace.
            """;

    public AgentResponse run(AgentRequest request) {
        String workingDir = (request.getWorkingDir() != null && !request.getWorkingDir().isBlank())
                ? request.getWorkingDir()
                : defaultWorkingDir;

        List<ChatMessage> messages = new ArrayList<>();
        messages.add(ChatMessage.system(SYSTEM_PROMPT));
        messages.add(ChatMessage.user(request.getInput()));

        List<ToolExecutionRecord> executions = new ArrayList<>();
        int totalTokens = 0;
        String finalResponse = null;

        for (int iteration = 0; iteration < maxToolIterations; iteration++) {
            log.info("Agent iteration {} — sending {} messages to LLM", iteration + 1, messages.size());

            ChatCompletionRequest llmRequest = ChatCompletionRequest.builder()
                    .messages(messages)
                    .tools(toolDispatcher.allDefinitions())
                    .toolChoice("auto")
                    .maxCompletionTokens(4096)
                    .build();

            ChatCompletionResponse llmResponse = openAIClient.complete(llmRequest);

            if (llmResponse.getUsage() != null) {
                totalTokens += llmResponse.getUsage().getTotalTokens();
            }

            ChatMessage assistantMessage = llmResponse.firstMessage();
            String finishReason = llmResponse.finishReason();

            log.info("LLM finish_reason: {}", finishReason);

            // No tool calls — we have the final answer
            if (!"tool_calls".equals(finishReason)) {
                finalResponse = assistantMessage != null ? assistantMessage.getContent() : "(no response)";
                break;
            }

            // Add assistant message (with tool_calls) to history
            messages.add(assistantMessage);

            // Execute all tool calls in this response
            List<ToolCall> toolCalls = assistantMessage.getToolCalls();
            for (ToolCall toolCall : toolCalls) {
                ToolExecutionRecord record = toolDispatcher.dispatch(toolCall, workingDir);
                executions.add(record);

                // Append tool result to message history
                messages.add(ChatMessage.toolResult(
                        toolCall.getId(),
                        toolCall.getFunction().getName(),
                        record.getOutput()
                ));
            }
        }

        if (finalResponse == null) {
            finalResponse = "Maximum tool iterations (" + maxToolIterations + ") reached. " +
                            "Completed " + executions.size() + " tool execution(s).";
        }

        return AgentResponse.builder()
                .finalResponse(finalResponse)
                .toolExecutions(executions)
                .totalTokensUsed(totalTokens)
                .build();
    }
}

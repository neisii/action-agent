package com.agent.tools;

import com.agent.model.openai.ToolDefinition;

/**
 * Contract that every agent tool must implement.
 * Each tool knows its own schema and how to execute itself.
 */
public interface AgentTool {

    /** Unique function name used in OpenAI tool schema (e.g. "git_init") */
    String name();

    /** OpenAI tool definition (schema + description) for the LLM. */
    ToolDefinition definition();

    /**
     * Execute the tool with the given JSON arguments string.
     *
     * @param jsonArguments raw JSON string from the LLM tool_call
     * @param workingDir    contextual working directory (may be overridden per-tool)
     * @return human-readable result string fed back to the LLM
     */
    String execute(String jsonArguments, String workingDir);
}

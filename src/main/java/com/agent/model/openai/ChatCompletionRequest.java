package com.agent.model.openai;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChatCompletionRequest {
    private String model;
    private List<ChatMessage> messages;
    private List<ToolDefinition> tools;

    @JsonProperty("tool_choice")
    private String toolChoice; // "auto" | "none" | "required"

    // o4-mini uses max_completion_tokens, not max_tokens
    @JsonProperty("max_completion_tokens")
    private Integer maxCompletionTokens;
}

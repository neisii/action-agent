package com.agent.model;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class AgentResponse {
    private String finalResponse;
    private List<ToolExecutionRecord> toolExecutions;
    private int totalTokensUsed;
}

package com.agent.model;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ToolExecutionRecord {
    private String toolCallId;
    private String toolName;
    private String arguments;   // raw JSON args
    private boolean success;
    private String output;
    private String error;
}

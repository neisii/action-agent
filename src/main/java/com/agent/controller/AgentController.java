package com.agent.controller;

import com.agent.model.AgentRequest;
import com.agent.model.AgentResponse;
import com.agent.service.AgentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;

    /**
     * POST /api/agent/run
     *
     * Body: { "input": "...", "workingDir": "..." (optional) }
     */
    @PostMapping("/run")
    public ResponseEntity<AgentResponse> run(@Valid @RequestBody AgentRequest request) {
        log.info("Agent request: input='{}' workingDir='{}'",
                request.getInput(), request.getWorkingDir());
        AgentResponse response = agentService.run(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("OK");
    }
}

package com.agent.service;

import com.agent.model.openai.ChatCompletionRequest;
import com.agent.model.openai.ChatCompletionResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Thin wrapper around the OpenAI Chat Completions API.
 * Uses Spring Boot 3.2's RestClient (synchronous, no WebFlux dependency).
 */
@Slf4j
@Component
public class OpenAIClient {

    private final RestClient restClient;

    @Value("${openai.model}")
    private String defaultModel;

    public OpenAIClient(
            @Value("${openai.api-key}") String apiKey,
            @Value("${openai.base-url}") String baseUrl
    ) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    /**
     * Send a chat completion request and return the parsed response.
     *
     * @throws org.springframework.web.client.HttpClientErrorException on 4xx
     * @throws org.springframework.web.client.HttpServerErrorException on 5xx
     */
    public ChatCompletionResponse complete(ChatCompletionRequest request) {
        if (request.getModel() == null) {
            request.setModel(defaultModel);
        }

        log.debug("OpenAI request: model={} messages={} tools={}",
                request.getModel(),
                request.getMessages().size(),
                request.getTools() == null ? 0 : request.getTools().size());

        ChatCompletionResponse response = restClient.post()
                .uri("/chat/completions")
                .body(request)
                .retrieve()
                .body(ChatCompletionResponse.class);

        log.debug("OpenAI response: finish_reason={} tokens={}",
                response.finishReason(),
                response.getUsage() == null ? "?" : response.getUsage().getTotalTokens());

        return response;
    }
}

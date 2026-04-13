package com.agent;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
        "openai.api-key=test-key",
        "openai.base-url=http://localhost",
        "openai.model=o4-mini"
})
class ActionOrientedAgentApplicationTests {

    @Test
    void contextLoads() {
        // Verifies Spring context starts without errors
    }
}

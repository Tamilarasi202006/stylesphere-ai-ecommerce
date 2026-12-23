package com.stylesphere.controller;

import com.stylesphere.service.AiServiceClient;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authenticated proxy endpoints forwarding requests to the FastAPI AI microservice.
 * Protected by SecurityConfig's .anyRequest().authenticated() rule.
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiServiceClient aiServiceClient;

    @PostMapping("/recommend/outfit")
    public Object recommendOutfit(@RequestBody Map<String, Object> payload) {
        return aiServiceClient.recommendOutfit(payload);
    }

    @PostMapping("/recommend/occasion")
    public Object recommendOccasion(@RequestBody Map<String, Object> payload) {
        return aiServiceClient.recommendOccasion(payload);
    }

    @PostMapping("/recommend/budget")
    public Object recommendBudget(@RequestBody Map<String, Object> payload) {
        return aiServiceClient.recommendBudget(payload);
    }

    @PostMapping("/recommend/alternatives")
    public Object recommendAlternatives(@RequestBody Map<String, Object> payload) {
        return aiServiceClient.recommendAlternatives(payload);
    }

    @PostMapping("/recommend/search")
    public Object recommendSearch(@RequestBody Map<String, Object> payload) {
        return aiServiceClient.recommendSearch(payload);
    }

    @PostMapping("/assistant/chat")
    public Object assistantChat(@RequestBody Map<String, Object> payload) {
        return aiServiceClient.assistantChat(payload);
    }
}

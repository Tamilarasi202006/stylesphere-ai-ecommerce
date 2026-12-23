package com.stylesphere.service;

import com.stylesphere.exception.AiServiceUnavailableException;
import com.stylesphere.exception.ResourceNotFoundException;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * HTTP gateway client forwarding authenticated requests to the FastAPI AI microservice.
 * Converts downtime, timeouts, and 5xx errors into AiServiceUnavailableException (503).
 */
@Service
public class AiServiceClient {

    private static final Logger log = LoggerFactory.getLogger(AiServiceClient.class);
    private static final String UNAVAILABLE_MESSAGE =
            "AI service is temporarily unavailable. Please try again later.";

    private final RestClient restClient;

    @Autowired
    public AiServiceClient(
            @Value("${app.ai-service.base-url:http://localhost:8000}") String baseUrl,
            @Value("${app.ai-service.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${app.ai-service.read-timeout-ms:10000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    /** Constructor used in unit tests with a pre-configured RestClient. */
    public AiServiceClient(RestClient restClient) {
        this.restClient = restClient;
    }

    public Object recommendOutfit(Map<String, Object> payload) {
        return post("/recommend/outfit", payload);
    }

    public Object recommendOccasion(Map<String, Object> payload) {
        return post("/recommend/occasion", payload);
    }

    public Object recommendBudget(Map<String, Object> payload) {
        return post("/recommend/budget", payload);
    }

    public Object recommendAlternatives(Map<String, Object> payload) {
        return post("/recommend/alternatives", payload);
    }

    public Object recommendSearch(Map<String, Object> payload) {
        return post("/recommend/search", payload);
    }

    public Object assistantChat(Map<String, Object> payload) {
        return post("/assistant/chat", payload);
    }

    private Object post(String path, Map<String, Object> payload) {
        try {
            return restClient.post()
                    .uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload != null ? payload : Map.of())
                    .retrieve()
                    .body(Object.class);
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == 400) {
                throw new IllegalArgumentException("Invalid request sent to AI service");
            }
            if (status == 404) {
                throw new ResourceNotFoundException("Requested resource was not found by AI service");
            }
            log.warn("AI service returned status {} for {}", status, path);
            throw new AiServiceUnavailableException(UNAVAILABLE_MESSAGE, ex);
        } catch (Exception ex) {
            log.warn("Failed to reach AI service on {}: {}", path, ex.getMessage());
            throw new AiServiceUnavailableException(UNAVAILABLE_MESSAGE, ex);
        }
    }
}

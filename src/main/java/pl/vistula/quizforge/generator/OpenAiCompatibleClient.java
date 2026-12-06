package pl.vistula.quizforge.generator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Calls an OpenAI-compatible "chat completions" endpoint (Groq, Google Gemini's OpenAI endpoint,
 * OpenRouter, a local Ollama...). The API key stays on the backend and is never sent to the browser.
 */
@Component
public class OpenAiCompatibleClient implements LlmClient {

    private final String baseUrl;
    private final String model;
    private final String apiKey;
    private final Duration timeout;
    private final ObjectMapper mapper;
    private final HttpClient http;

    public OpenAiCompatibleClient(@Value("${app.ai.base-url}") String baseUrl,
                                  @Value("${app.ai.model}") String model,
                                  @Value("${app.ai.api-key:}") String apiKey,
                                  @Value("${app.ai.timeout-seconds:40}") int timeoutSeconds,
                                  ObjectMapper mapper) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.model = model;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        this.mapper = mapper;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    @Override
    public String modelName() {
        return model;
    }

    @Override
    public String chat(String systemPrompt, String userPrompt) {
        if (!isConfigured()) {
            throw new GenerationException("AI is not configured (AI_API_KEY is empty)");
        }
        try {
            ObjectNode body = mapper.createObjectNode();
            body.put("model", model);
            body.put("temperature", 0.3);
            body.putObject("response_format").put("type", "json_object");
            ArrayNode messages = body.putArray("messages");
            messages.addObject().put("role", "system").put("content", systemPrompt);
            messages.addObject().put("role", "user").put("content", userPrompt);

            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 429) {
                throw new GenerationException("AI rate limit reached (HTTP 429)");
            }
            if (response.statusCode() / 100 != 2) {
                throw new GenerationException("AI service returned HTTP " + response.statusCode());
            }
            JsonNode content = mapper.readTree(response.body()).path("choices").path(0).path("message").path("content");
            if (!content.isTextual() || content.asText().isBlank()) {
                throw new GenerationException("AI response has no message content");
            }
            return content.asText();
        } catch (HttpTimeoutException e) {
            throw new GenerationException("AI service timed out after " + timeout.toSeconds() + " s", e);
        } catch (IOException e) {
            throw new GenerationException("Could not reach the AI service: " + e.getClass().getSimpleName(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GenerationException("AI request was interrupted", e);
        }
    }
}

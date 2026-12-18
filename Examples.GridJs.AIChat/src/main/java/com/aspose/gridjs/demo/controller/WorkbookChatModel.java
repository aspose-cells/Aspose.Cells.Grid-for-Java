package com.aspose.gridjs.demo.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class WorkbookChatModel {
    private static final Logger LOG = LoggerFactory.getLogger(WorkbookChatModel.class);
    private static final int MAX_RESPONSE_BYTES = 1024 * 1024;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10)).build();
    private final URI endpoint;
    private final String model;
    private final String apiKey;
    private final Duration timeout;

    public WorkbookChatModel(ObjectMapper json,
                             @Value("${gridjs.chat.model-url:}") String modelUrl,
                             @Value("${gridjs.chat.model:}") String model,
                             @Value("${gridjs.chat.api-key:}") String apiKey,
                             @Value("${gridjs.chat.model-timeout-ms:30000}") long timeoutMs) {
        modelUrl = modelUrl.strip();
        model = model.strip();
        if (modelUrl.isEmpty() != model.isEmpty() || timeoutMs <= 0) {
            throw new IllegalArgumentException("Set both chat model properties and use a positive timeout.");
        }
        this.endpoint = modelUrl.isEmpty() ? null : URI.create(modelUrl);
        if (endpoint != null && (endpoint.getHost() == null || endpoint.getUserInfo() != null ||
            !("https".equalsIgnoreCase(endpoint.getScheme()) || "http".equalsIgnoreCase(endpoint.getScheme())))) {
            throw new IllegalArgumentException("gridjs.chat.model-url must be a full HTTP or HTTPS URL.");
        }
        this.json = json;
        this.model = model;
        this.apiKey = apiKey;
        this.timeout = Duration.ofMillis(timeoutMs);
    }

    public boolean isConfigured() {
        return endpoint != null;
    }

    public ObjectNode complete(ArrayNode messages, ArrayNode tools, String modelOverride)
        throws IOException, InterruptedException {
        ObjectNode payload = json.createObjectNode();
        payload.put("model", modelOverride.isEmpty() ? model : modelOverride);
        payload.put("stream", false);
        payload.set("messages", messages);
        if (!tools.isEmpty()) {
            payload.set("tools", tools);
        }

        HttpRequest.Builder request = HttpRequest.newBuilder(endpoint)
            .timeout(timeout)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)));
        if (!apiKey.isEmpty()) {
            request.header("Authorization", "Bearer " + apiKey);
        }

        HttpResponse<byte[]> response = http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            LOG.warn("Model service returned HTTP {}", response.statusCode());
            throw new IOException("Model service rejected the request.");
        }
        byte[] content = response.body();
        if (content.length > MAX_RESPONSE_BYTES) {
            throw new IOException("Model response exceeds 1 MiB.");
        }
        JsonNode reply = json.readTree(content).path("choices").path(0).path("message");
        if (!(reply instanceof ObjectNode message)) {
            throw new IOException("Model response has no assistant message.");
        }
        if (!message.hasNonNull("role")) {
            message.put("role", "assistant");
        }
        if (!"assistant".equals(message.path("role").asText())) {
            throw new IOException("The model returned an unexpected message role.");
        }
        if (message.path("content") instanceof ArrayNode parts) {
            StringBuilder text = new StringBuilder();
            for (JsonNode part : parts) {
                if (part.path("text").isTextual()) {
                    text.append(part.path("text").textValue());
                }
            }
            message.put("content", text.toString());
        }
        for (JsonNode call : message.path("tool_calls")) {
            if (call.path("function") instanceof ObjectNode function &&
                function.path("arguments").isObject()) {
                function.put("arguments", json.writeValueAsString(function.get("arguments")));
            }
        }
        return message;
    }
}

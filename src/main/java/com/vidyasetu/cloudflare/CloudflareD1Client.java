package com.vidyasetu.cloudflare;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

@Component
public class CloudflareD1Client {

    private static final Logger log = LoggerFactory.getLogger(CloudflareD1Client.class);

    private final RestClient restClient;

    public CloudflareD1Client(
            @Value("${cloudflare.d1.api-url}") String apiUrl,
            @Value("${cloudflare.d1.backend-secret}") String secret) {

        this.restClient = RestClient.builder()
                .baseUrl(apiUrl)
                .defaultHeader("X-Backend-Secret", secret)
                .defaultHeader("Content-Type", "application/json")
                .build();
    }

    public JsonNode query(String sql, List<Object> params) {
        JsonNode response;
        try {
            response = restClient.post()
                    .uri("/query")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "sql", sql,
                            "params", params
                    ))
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException ex) {
            log.error("D1 /query failed: {} {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw ex;
        } catch (Exception ex) {
            log.error("D1 /query failed: {}", ex.toString());
            throw ex;
        }

        if (response == null ||
                !response.path("success").asBoolean(false)) {
            log.error("D1 /query unsuccessful response: {}", response);
            throw new D1ApiException("D1 Worker request failed");
        }

        JsonNode result = response.path("result").path(0);

        return validateResult(result);
    }

    public List<JsonNode> batch(List<D1BatchStatement> statements) {
        if (statements == null || statements.isEmpty()) {
            throw new IllegalArgumentException("At least one D1 batch statement is required.");
        }

        List<Map<String, Object>> requestStatements = statements.stream()
                .map(statement -> Map.<String, Object>of(
                        "sql", statement.sql(),
                        "params", statement.params()))
                .toList();
        JsonNode response;
        try {
            response = restClient.post()
                    .uri("/batch")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("statements", requestStatements))
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException ex) {
            log.error("D1 /batch failed: {} {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw ex;
        } catch (Exception ex) {
            log.error("D1 /batch failed: {}", ex.toString());
            throw ex;
        }

        if (response == null || !response.path("success").asBoolean(false)) {
            log.error("D1 /batch unsuccessful response: {}", response);
            throw new D1ApiException("D1 batch request failed");
        }

        JsonNode results = response.path("result");
        if (!results.isArray() || results.size() != statements.size()) {
            throw new D1ApiException("D1 batch response did not contain a result for each statement.");
        }

        List<JsonNode> validatedResults = new ArrayList<>();
        results.forEach(result -> validatedResults.add(validateResult(result)));
        return List.copyOf(validatedResults);
    }

    public List<JsonNode> queryRows(String sql, List<Object> params) {

        JsonNode results = query(sql, params).path("results");

        List<JsonNode> rows = new ArrayList<>();

        results.forEach(rows::add);

        return rows;
    }

    public long changes(String sql, List<Object> params) {

        JsonNode changes = query(sql, params)
                .path("meta")
                .path("changes");

        if (!changes.canConvertToLong()) {
            throw new D1ApiException(
                    "D1 response is missing numeric meta.changes");
        }

        return changes.asLong();
    }

    public long batchChanges(JsonNode result) {
        JsonNode changes = result.path("meta").path("changes");
        if (!changes.canConvertToLong()) {
            throw new D1ApiException("D1 batch result is missing numeric meta.changes.");
        }
        return changes.asLong();
    }

    private JsonNode validateResult(JsonNode result) {
        if (result == null
                || result.isMissingNode()
                || !result.path("results").isArray()
                || !result.path("meta").isObject()) {
            throw new D1ApiException("Invalid D1 response structure");
        }
        return result;
    }
}

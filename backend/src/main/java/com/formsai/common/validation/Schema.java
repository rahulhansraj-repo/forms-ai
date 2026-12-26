package com.formsai.common.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public abstract class Schema {

    protected static final JsonNodeFactory NODES = JsonNodeFactory.instance;
    private static final int MAX_REPORTED_ISSUES = 10;

    public record Issue(String path, String message) {
    }

    public record Result(JsonNode value, List<Issue> issues) {

        public boolean valid() {
            return issues.isEmpty();
        }

        public Map<String, Object> details() {
            return Map.of("issues", issues.subList(0, Math.min(issues.size(), MAX_REPORTED_ISSUES)));
        }
    }

    public final Result parse(JsonNode input) {
        List<Issue> issues = new ArrayList<>();
        JsonNode value = check(input, "", issues);
        return new Result(value, List.copyOf(issues));
    }

    protected abstract JsonNode check(JsonNode input, String path, List<Issue> issues);

    public abstract ObjectNode toJsonSchema();

    protected static JsonNode reject(List<Issue> issues, String path, String message) {
        issues.add(new Issue(path, message));
        return null;
    }

    protected static JsonNode rejectType(List<Issue> issues, String path, String expected, JsonNode input) {
        String received = input == null ? "undefined" : input.getNodeType().name().toLowerCase(java.util.Locale.ROOT);
        return reject(issues, path, "Invalid input: expected " + expected + ", received " + received);
    }

    protected static String join(String path, Object key) {
        return path.isEmpty() ? String.valueOf(key) : path + "." + key;
    }

    protected static ObjectNode typed(String type) {
        return NODES.objectNode().put("type", type);
    }
}

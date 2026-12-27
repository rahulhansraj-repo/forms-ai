package com.formsai.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.formsai.exception.AiException;
import com.formsai.model.form.QuestionType;
import com.formsai.validation.Schema;
import java.util.Arrays;

public final class AiOutput {

    private AiOutput() {
    }

    public static JsonNode parse(Schema schema, JsonNode output, String purpose) {
        Schema.Result result = schema.parse(sanitize(output));
        if (!result.valid()) {
            throw AiException.rejected("The AI response for " + purpose + " could not be used.", result.details());
        }
        return result.value();
    }

    public static JsonNode sanitize(JsonNode output) {
        if (output.isArray()) {
            ArrayNode cleaned = JsonNodeFactory.instance.arrayNode();
            output.forEach(entry -> cleaned.add(sanitize(entry)));
            return cleaned;
        }
        if (!output.isObject()) {
            return output;
        }
        ObjectNode cleaned = JsonNodeFactory.instance.objectNode();
        output.properties().forEach(field -> {
            if (!field.getValue().isNull()) {
                cleaned.set(field.getKey(), sanitize(field.getValue()));
            }
        });
        removeUnusedQuestionSettings(cleaned);
        return cleaned;
    }

    private static void removeUnusedQuestionSettings(ObjectNode node) {
        QuestionType type = node.path("title").isTextual() ? questionType(node.path("type").asText()) : null;
        JsonNode options = node.path("options");
        if (options.isArray() && (options.isEmpty() || type != null && !type.isChoice())) {
            node.remove("options");
        }
        JsonNode scale = node.path("scale");
        boolean placeholder = !scale.path("max").isNumber() || scale.path("max").doubleValue() < 2;
        if (scale.isObject() && (placeholder || type != null && type != QuestionType.LINEAR_SCALE)) {
            node.remove("scale");
        }
    }

    private static QuestionType questionType(String name) {
        return Arrays.stream(QuestionType.values()).filter(type -> type.name().equals(name)).findFirst().orElse(null);
    }
}

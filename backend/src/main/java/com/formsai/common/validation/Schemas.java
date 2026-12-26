package com.formsai.common.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.formsai.common.Text;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

public final class Schemas {

    private Schemas() {
    }

    public static TextSchema text() {
        return new TextSchema(false, UnaryOperator.identity(), List.of());
    }

    public static TextSchema trimmedText() {
        return new TextSchema(false, Text::trim, List.of());
    }

    public static TextSchema scalarText() {
        return new TextSchema(true, UnaryOperator.identity(), List.of());
    }

    public static Schema bool() {
        return new Schema() {
            @Override
            protected JsonNode check(JsonNode input, String path, List<Issue> issues) {
                return input != null && input.isBoolean() ? input : rejectType(issues, path, "boolean", input);
            }

            @Override
            public ObjectNode toJsonSchema() {
                return typed("boolean");
            }
        };
    }

    public static Schema integer(long min, long max) {
        return new Schema() {
            @Override
            protected JsonNode check(JsonNode input, String path, List<Issue> issues) {
                if (input == null || !input.isNumber()) {
                    return rejectType(issues, path, "number", input);
                }
                double value = input.doubleValue();
                if (value != Math.rint(value)) {
                    return reject(issues, path, "Invalid input: expected int, received number");
                }
                if (value < min) {
                    return reject(issues, path, "Too small: expected number to be >=" + min);
                }
                if (value > max) {
                    return reject(issues, path, "Too big: expected number to be <=" + max);
                }
                return NODES.numberNode((long) value);
            }

            @Override
            public ObjectNode toJsonSchema() {
                ObjectNode schema = typed("integer");
                if (max - min == 1) {
                    schema.putArray("enum").add(min).add(max);
                }
                return schema;
            }
        };
    }

    public static Schema oneOf(Class<? extends Enum<?>> type) {
        return oneOf(Arrays.stream(type.getEnumConstants()).map(Enum::name).toArray(String[]::new));
    }

    public static Schema oneOf(String... values) {
        List<String> allowed = List.of(values);
        return new Schema() {
            @Override
            protected JsonNode check(JsonNode input, String path, List<Issue> issues) {
                return input != null && input.isTextual() && allowed.contains(input.textValue())
                        ? input
                        : reject(issues, path, "Invalid option: expected one of " + String.join("|", allowed));
            }

            @Override
            public ObjectNode toJsonSchema() {
                ObjectNode schema = typed("string");
                allowed.forEach(schema.putArray("enum")::add);
                return schema;
            }
        };
    }

    public static Schema anything() {
        return new Schema() {
            @Override
            protected JsonNode check(JsonNode input, String path, List<Issue> issues) {
                return input == null ? NullNode.instance : input;
            }

            @Override
            public ObjectNode toJsonSchema() {
                return NODES.objectNode();
            }
        };
    }

    public static Schema nullable(Schema schema) {
        return new Schema() {
            @Override
            protected JsonNode check(JsonNode input, String path, List<Issue> issues) {
                return input != null && input.isNull() ? input : schema.check(input, path, issues);
            }

            @Override
            public ObjectNode toJsonSchema() {
                return anyOf(List.of(schema.toJsonSchema(), typed("null")));
            }
        };
    }

    public static Schema list(Schema items, int min, int max) {
        return list(items, min, max, "Too small: expected array to have >=" + min + " items");
    }

    public static Schema list(Schema items, int min, int max, String tooFewMessage) {
        return new Schema() {
            @Override
            protected JsonNode check(JsonNode input, String path, List<Issue> issues) {
                if (input == null || !input.isArray()) {
                    return rejectType(issues, path, "array", input);
                }
                int issuesBefore = issues.size();
                ArrayNode result = NODES.arrayNode();
                for (int index = 0; index < input.size(); index++) {
                    JsonNode item = items.check(input.get(index), join(path, index), issues);
                    result.add(item);
                }
                if (input.size() < min) {
                    reject(issues, path, tooFewMessage);
                }
                if (input.size() > max) {
                    reject(issues, path, "Too big: expected array to have <=" + max + " items");
                }
                return issues.size() == issuesBefore ? result : null;
            }

            @Override
            public ObjectNode toJsonSchema() {
                ObjectNode schema = typed("array");
                schema.set("items", items.toJsonSchema());
                return schema;
            }
        };
    }

    public static ObjectSchema object() {
        return new ObjectSchema(false);
    }

    public static ObjectSchema strictObject() {
        return new ObjectSchema(true);
    }

    public static ObjectSchema variant(Enum<?> type) {
        return variant(type.name());
    }

    public static ObjectSchema variant(String type) {
        ObjectSchema schema = strictObject().required("type", oneOf(type));
        schema.type = type;
        return schema;
    }

    public static Schema oneOfTypes(ObjectSchema... variants) {
        Map<String, ObjectSchema> byType = new LinkedHashMap<>();
        for (ObjectSchema variant : variants) {
            byType.put(variant.type, variant);
        }
        return new Schema() {
            @Override
            protected JsonNode check(JsonNode input, String path, List<Issue> issues) {
                if (input == null || !input.isObject()) {
                    return rejectType(issues, path, "object", input);
                }
                ObjectSchema variant = byType.get(input.path("type").asText());
                return variant == null
                        ? reject(issues, join(path, "type"), "Invalid input")
                        : variant.check(input, path, issues);
            }

            @Override
            public ObjectNode toJsonSchema() {
                return anyOf(byType.values().stream().map(Schema::toJsonSchema).toList());
            }
        };
    }

    private static ObjectNode anyOf(List<ObjectNode> options) {
        ObjectNode schema = Schema.NODES.objectNode();
        schema.putArray("anyOf").addAll(options);
        return schema;
    }

    public static final class TextSchema extends Schema {

        private record Rule(Predicate<String> accepts, String message) {
        }

        private final boolean acceptsScalars;
        private final UnaryOperator<String> normalize;
        private final List<Rule> rules;

        private TextSchema(boolean acceptsScalars, UnaryOperator<String> normalize, List<Rule> rules) {
            this.acceptsScalars = acceptsScalars;
            this.normalize = normalize;
            this.rules = rules;
        }

        public TextSchema trimmed() {
            return new TextSchema(acceptsScalars, value -> Text.trim(normalize.apply(value)), rules);
        }

        public TextSchema upperCase() {
            return new TextSchema(acceptsScalars, value -> Text.upper(normalize.apply(value)), rules);
        }

        public TextSchema min(int length) {
            return min(length, "Too small: expected string to have >=" + length + " characters");
        }

        public TextSchema min(int length, String message) {
            return matching(value -> value.length() >= length, message);
        }

        public TextSchema max(int length) {
            return matching(value -> value.length() <= length, "Too big: expected string to have <=" + length + " characters");
        }

        public TextSchema matching(Predicate<String> accepts, String message) {
            List<Rule> extended = new java.util.ArrayList<>(rules);
            extended.add(new Rule(accepts, message));
            return new TextSchema(acceptsScalars, normalize, List.copyOf(extended));
        }

        @Override
        protected JsonNode check(JsonNode input, String path, List<Issue> issues) {
            boolean acceptable = input != null
                    && (input.isTextual() || acceptsScalars && (input.isNumber() || input.isBoolean()));
            if (!acceptable) {
                return rejectType(issues, path, "string", input);
            }
            String value = normalize.apply(plainText(input));
            int issuesBefore = issues.size();
            for (Rule rule : rules) {
                if (!rule.accepts().test(value)) {
                    reject(issues, path, rule.message());
                }
            }
            return issues.size() == issuesBefore ? NODES.textNode(value) : null;
        }

        private String plainText(JsonNode input) {
            if (input.isFloatingPointNumber()) {
                double value = input.doubleValue();
                return value == Math.rint(value) && Math.abs(value) < 1e15 ? String.valueOf((long) value) : String.valueOf(value);
            }
            return input.asText();
        }

        @Override
        public ObjectNode toJsonSchema() {
            if (!acceptsScalars) {
                return typed("string");
            }
            ObjectNode schema = Schema.NODES.objectNode();
            schema.putArray("type").add("string").add("number").add("boolean");
            return schema;
        }
    }

    public static final class ObjectSchema extends Schema {

        private record Property(Schema schema, boolean optional, JsonNode defaultValue) {
        }

        private final boolean strict;
        private final Map<String, Property> properties = new LinkedHashMap<>();
        private Predicate<JsonNode> condition = value -> true;
        private String conditionMessage = "";
        private String type;

        private ObjectSchema(boolean strict) {
            this.strict = strict;
        }

        public ObjectSchema required(String name, Schema schema) {
            properties.put(name, new Property(schema, false, null));
            return this;
        }

        public ObjectSchema optional(String name, Schema schema) {
            properties.put(name, new Property(schema, true, null));
            return this;
        }

        public ObjectSchema withDefault(String name, Schema schema, JsonNode defaultValue) {
            properties.put(name, new Property(schema, true, defaultValue));
            return this;
        }

        public ObjectSchema withDefault(String name, Schema schema, String defaultValue) {
            return withDefault(name, schema, NODES.textNode(defaultValue));
        }

        public ObjectSchema when(Predicate<JsonNode> accepts, String message) {
            this.condition = accepts;
            this.conditionMessage = message;
            return this;
        }

        @Override
        protected JsonNode check(JsonNode input, String path, List<Issue> issues) {
            if (input == null || !input.isObject()) {
                return rejectType(issues, path, "object", input);
            }
            int issuesBefore = issues.size();
            ObjectNode result = NODES.objectNode();
            properties.forEach((name, property) -> {
                JsonNode value = input.get(name);
                if (value != null || !property.optional()) {
                    result.set(name, property.schema().check(value, join(path, name), issues));
                } else if (property.defaultValue() != null) {
                    result.set(name, property.defaultValue().deepCopy());
                }
            });
            if (strict) {
                input.fieldNames().forEachRemaining(name -> {
                    if (!properties.containsKey(name)) {
                        reject(issues, path, "Unrecognized key: \"" + name + "\"");
                    }
                });
            }
            if (issues.size() == issuesBefore && !condition.test(result)) {
                reject(issues, path, conditionMessage);
            }
            return issues.size() == issuesBefore ? result : null;
        }

        @Override
        public ObjectNode toJsonSchema() {
            ObjectNode schema = typed("object");
            ObjectNode described = schema.putObject("properties");
            properties.forEach((name, property) -> described.set(name, property.schema().toJsonSchema()));
            ArrayNode required = NODES.arrayNode();
            properties.forEach((name, property) -> {
                if (!property.optional()) {
                    required.add(name);
                }
            });
            if (!required.isEmpty()) {
                schema.set("required", required);
            }
            return schema;
        }
    }
}

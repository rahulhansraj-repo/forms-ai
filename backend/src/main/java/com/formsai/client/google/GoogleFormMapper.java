package com.formsai.client.google;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.formsai.client.google.GoogleFormSnapshot.Item;
import com.formsai.client.google.GoogleFormSnapshot.ItemKind;
import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormSchema.Question;
import com.formsai.model.form.FormSchema.Scale;
import com.formsai.model.form.FormSchema.Section;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class GoogleFormMapper {

    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;
    private static final Pattern LINE_BREAK = Text.pattern("\\s*\\n\\s*");

    private GoogleFormMapper() {
    }

    public static List<ObjectNode> toItems(FormSchema form) {
        List<ObjectNode> items = new ArrayList<>();
        for (int index = 0; index < form.sections().size(); index++) {
            Section section = form.sections().get(index);
            String title = singleLine(section.title());
            if (index > 0) {
                items.add(item(title.isEmpty() ? "Section " + (index + 1) : title, "pageBreakItem", NODES.objectNode(), section.description()));
            } else if (!title.isEmpty()) {
                items.add(item(title, "textItem", NODES.objectNode(), section.description()));
            }
            section.questions().forEach(question -> items.add(questionItem(question)));
        }
        return items;
    }

    public static Item toSnapshotItem(JsonNode item) {
        String title = trimmed(item, "title");
        String description = trimmed(item, "description");
        if (item.has("questionItem")) {
            return new Item(ItemKind.QUESTION, title, description, toSnapshotQuestion(item.path("questionItem").path("question")));
        }
        ItemKind kind = item.has("pageBreakItem") ? ItemKind.PAGE_BREAK : item.has("textItem") ? ItemKind.TEXT : ItemKind.OTHER;
        return new Item(kind, title, description, null);
    }

    private static ObjectNode questionItem(Question question) {
        ObjectNode content = NODES.objectNode().put("required", question.required());
        switch (question.type()) {
            case SHORT_ANSWER, EMAIL -> content.putObject("textQuestion").put("paragraph", false);
            case PARAGRAPH -> content.putObject("textQuestion").put("paragraph", true);
            case MULTIPLE_CHOICE -> addChoices(content, "RADIO", question.options());
            case CHECKBOXES -> addChoices(content, "CHECKBOX", question.options());
            case DROPDOWN -> addChoices(content, "DROP_DOWN", question.options());
            case LINEAR_SCALE -> addScale(content, question.scale());
            case DATE -> content.putObject("dateQuestion").put("includeYear", true).put("includeTime", false);
            case TIME -> content.putObject("timeQuestion").put("duration", false);
        }
        ObjectNode questionItem = NODES.objectNode();
        questionItem.set("question", content);
        return item(singleLine(question.title()), "questionItem", questionItem, question.description());
    }

    private static void addChoices(ObjectNode content, String type, List<String> options) {
        ObjectNode choice = content.putObject("choiceQuestion").put("type", type);
        var values = choice.putArray("options");
        options.forEach(option -> values.addObject().put("value", option));
    }

    private static void addScale(ObjectNode content, Scale scale) {
        ObjectNode node = content.putObject("scaleQuestion").put("low", scale.min()).put("high", scale.max());
        if (!scale.minLabel().isEmpty()) {
            node.put("lowLabel", scale.minLabel());
        }
        if (!scale.maxLabel().isEmpty()) {
            node.put("highLabel", scale.maxLabel());
        }
    }

    private static ObjectNode item(String title, String kind, ObjectNode content, String description) {
        ObjectNode item = NODES.objectNode().put("title", title);
        item.set(kind, content);
        return Text.trim(description).isEmpty() ? item : item.put("description", description);
    }

    private static GoogleFormSnapshot.Question toSnapshotQuestion(JsonNode question) {
        List<String> options = new ArrayList<>();
        question.path("choiceQuestion").path("options").forEach(option -> options.add(trimmed(option, "value")));
        JsonNode scale = question.path("scaleQuestion");
        return new GoogleFormSnapshot.Question(questionKind(question), question.path("required").asBoolean(), options,
                scale.isMissingNode() ? null : new GoogleFormSnapshot.Scale(scale.path("low").asInt(), scale.path("high").asInt(),
                        trimmed(scale, "lowLabel"), trimmed(scale, "highLabel")));
    }

    private static String questionKind(JsonNode question) {
        if (question.has("textQuestion")) {
            return question.path("textQuestion").path("paragraph").asBoolean() ? "PARAGRAPH_TEXT" : "TEXT";
        }
        if (question.has("choiceQuestion")) {
            return "CHOICE_" + question.path("choiceQuestion").path("type").asText("UNSPECIFIED");
        }
        if (question.has("scaleQuestion")) {
            return "SCALE";
        }
        if (question.has("dateQuestion")) {
            return "DATE";
        }
        return question.has("timeQuestion") ? "TIME" : "UNKNOWN";
    }

    private static String trimmed(JsonNode node, String field) {
        return Text.trim(node.path(field).asText());
    }

    private static String singleLine(String text) {
        return Text.trim(LINE_BREAK.matcher(text).replaceAll(" "));
    }
}

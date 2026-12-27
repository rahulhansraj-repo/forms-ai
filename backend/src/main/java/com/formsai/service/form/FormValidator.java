package com.formsai.service.form;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.exception.ValidationException;
import com.formsai.model.form.FormEditor;
import com.formsai.model.form.FormOperation;
import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormSchema.Question;
import com.formsai.model.form.FormSchema.Section;
import com.formsai.model.form.QuestionInput;
import com.formsai.util.Json;
import com.formsai.validation.FormDefinitions;
import com.formsai.validation.Schema;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class FormValidator {

    private record Blueprint(String title, String description, List<BlueprintSection> sections) {
    }

    private record BlueprintSection(String title, String description, List<QuestionInput> questions) {
    }

    public FormSchema validate(FormSchema candidate) {
        JsonNode value = parse(FormDefinitions.STORED_FORM, Json.toTree(candidate), "The form is not valid.");
        FormSchema form = Json.convert(value, FormSchema.class);
        FormSchema normalized = new FormSchema(form.title(), form.description(), form.sections().stream()
                .map(section -> new Section(section.id(), section.title(), section.description(),
                        section.questions().stream().map(Question::normalized).toList()))
                .toList());
        requireQuestionLimit(normalized);
        requireUniqueIds(normalized);
        return normalized;
    }

    public FormSchema fromBlueprint(JsonNode candidate) {
        Blueprint blueprint = Json.convert(
                parse(FormDefinitions.BLUEPRINT, candidate, "The generated form is not valid."), Blueprint.class);
        return validate(new FormSchema(blueprint.title(), blueprint.description(), blueprint.sections().stream()
                .map(section -> new Section(Section.newId(), section.title(), section.description(),
                        section.questions().stream().map(Question::create).toList()))
                .toList()));
    }

    public List<FormOperation> parseOperations(JsonNode candidate) {
        JsonNode value = parse(FormDefinitions.OPERATIONS, candidate, "The requested form changes are not valid.");
        return Json.convert(value, new TypeReference<List<FormOperation>>() {
        });
    }

    public FormSchema apply(FormSchema form, List<FormOperation> operations) {
        return validate(FormEditor.apply(form, operations));
    }

    private JsonNode parse(Schema schema, JsonNode candidate, String message) {
        Schema.Result result = schema.parse(candidate);
        if (!result.valid()) {
            throw new ValidationException(message, result.details());
        }
        return result.value();
    }

    private void requireQuestionLimit(FormSchema form) {
        if (form.questionCount() > FormDefinitions.MAX_QUESTIONS) {
            throw new ValidationException("A form can have at most " + FormDefinitions.MAX_QUESTIONS + " questions.");
        }
    }

    private void requireUniqueIds(FormSchema form) {
        Set<String> ids = new HashSet<>();
        for (Section section : form.sections()) {
            requireUnclaimed(ids, section.id());
            section.questions().forEach(question -> requireUnclaimed(ids, question.id()));
        }
    }

    private void requireUnclaimed(Set<String> ids, String id) {
        if (!ids.add(id)) {
            throw new ValidationException("Every section and question needs a unique identifier.", Map.of("identifier", id));
        }
    }
}

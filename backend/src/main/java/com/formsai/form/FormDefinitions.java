package com.formsai.form;

import static com.formsai.common.validation.Schemas.bool;
import static com.formsai.common.validation.Schemas.integer;
import static com.formsai.common.validation.Schemas.list;
import static com.formsai.common.validation.Schemas.object;
import static com.formsai.common.validation.Schemas.oneOf;
import static com.formsai.common.validation.Schemas.oneOfTypes;
import static com.formsai.common.validation.Schemas.strictObject;
import static com.formsai.common.validation.Schemas.trimmedText;
import static com.formsai.common.validation.Schemas.variant;

import com.fasterxml.jackson.databind.node.BooleanNode;
import com.formsai.common.validation.Schema;
import com.formsai.common.validation.Schemas.ObjectSchema;
import java.util.regex.Pattern;

public final class FormDefinitions {

    static final int MAX_QUESTIONS = 200;
    private static final int MAX_TITLE = 300;
    private static final int MAX_DESCRIPTION = 4000;
    private static final int MAX_SECTIONS = 50;
    private static final int MAX_OPTIONS = 100;
    private static final int MAX_OPERATIONS = 100;
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9_-]+");

    private static final Schema ID = trimmedText().min(1).max(64).matching(value -> IDENTIFIER.matcher(value).matches(),
            "Identifiers may only contain letters, numbers, underscores and dashes.");
    private static final Schema TITLE = trimmedText().min(1, "A title is required.").max(MAX_TITLE);
    private static final Schema SECTION_TITLE = trimmedText().max(MAX_TITLE);
    private static final Schema DESCRIPTION = trimmedText().max(MAX_DESCRIPTION);
    private static final Schema SCALE_LABEL = trimmedText().max(100);
    private static final Schema TYPE = oneOf(QuestionType.class);
    private static final Schema OPTIONS = list(trimmedText().min(1, "Options cannot be empty.").max(300), 0, MAX_OPTIONS);
    private static final Schema INDEX = integer(0, Long.MAX_VALUE);
    private static final Schema SCALE = strictObject()
            .required("min", integer(0, 1))
            .required("max", integer(2, 10))
            .withDefault("minLabel", SCALE_LABEL, "")
            .withDefault("maxLabel", SCALE_LABEL, "");

    public static final Schema QUESTION_INPUT = questionFields(strictObject());

    private static final Schema QUESTION_CHANGES = strictObject()
            .optional("type", TYPE)
            .optional("title", TITLE)
            .optional("description", DESCRIPTION)
            .optional("required", bool())
            .optional("options", OPTIONS)
            .optional("scale", SCALE)
            .when(changes -> !changes.isEmpty(), "At least one change is required.");

    static final Schema STORED_FORM = strictObject()
            .required("title", TITLE)
            .withDefault("description", DESCRIPTION, "")
            .required("sections", list(strictObject()
                            .required("id", ID)
                            .withDefault("title", SECTION_TITLE, "")
                            .withDefault("description", DESCRIPTION, "")
                            .required("questions", list(questionFields(strictObject()).required("id", ID), 0, MAX_QUESTIONS)),
                    1, MAX_SECTIONS, "A form needs at least one section."));

    public static final Schema BLUEPRINT = object()
            .required("title", TITLE)
            .withDefault("description", DESCRIPTION, "")
            .required("sections", list(object()
                            .withDefault("title", SECTION_TITLE, "")
                            .withDefault("description", DESCRIPTION, "")
                            .required("questions", list(QUESTION_INPUT, 0, MAX_QUESTIONS)),
                    1, MAX_SECTIONS));

    public static final Schema OPERATION = oneOfTypes(
            variant("UPDATE_TITLE").required("title", TITLE),
            variant("UPDATE_DESCRIPTION").required("description", DESCRIPTION),
            variant("ADD_SECTION").required("title", SECTION_TITLE).optional("description", DESCRIPTION).optional("index", INDEX),
            variant("UPDATE_SECTION").required("sectionId", ID).optional("title", SECTION_TITLE).optional("description", DESCRIPTION),
            variant("REMOVE_SECTION").required("sectionId", ID),
            variant("REORDER_SECTION").required("sectionId", ID).required("index", INDEX),
            variant("ADD_QUESTION").required("question", QUESTION_INPUT).optional("sectionId", ID).optional("index", INDEX),
            variant("UPDATE_QUESTION").required("questionId", ID).required("changes", QUESTION_CHANGES),
            variant("REMOVE_QUESTION").required("questionId", ID),
            variant("REORDER_QUESTION").required("questionId", ID).optional("sectionId", ID).required("index", INDEX));

    static final Schema OPERATIONS = list(OPERATION, 1, MAX_OPERATIONS);

    private FormDefinitions() {
    }

    private static ObjectSchema questionFields(ObjectSchema question) {
        return question
                .required("type", TYPE)
                .required("title", TITLE)
                .withDefault("description", DESCRIPTION, "")
                .withDefault("required", bool(), BooleanNode.FALSE)
                .optional("options", OPTIONS)
                .optional("scale", SCALE);
    }
}

package com.formsai.ai;

import static com.formsai.common.validation.Schemas.anything;
import static com.formsai.common.validation.Schemas.list;
import static com.formsai.common.validation.Schemas.nullable;
import static com.formsai.common.validation.Schemas.object;
import static com.formsai.common.validation.Schemas.oneOf;
import static com.formsai.common.validation.Schemas.trimmedText;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.formsai.chat.ChatIntent;
import com.formsai.common.validation.Schema;
import com.formsai.form.FormDefinitions;

public final class AiSchemas {

    private static final Schema CLARIFICATION = nullable(trimmedText().min(1).max(500));

    public static final Schema INTENT = object()
            .required("intent", oneOf(ChatIntent.class))
            .optional("clarificationQuestion", CLARIFICATION);

    public static final Schema OPERATION_PLAN = operationPlan(anything());

    public static final Schema DETAILED_OPERATION_PLAN = operationPlan(FormDefinitions.OPERATION);

    public static final Schema SUGGESTIONS = object()
            .required("formTitle", trimmedText().min(1).max(300))
            .withDefault("baseQuestions", list(FormDefinitions.QUESTION_INPUT, 0, 50), JsonNodeFactory.instance.arrayNode())
            .required("suggestions", list(FormDefinitions.QUESTION_INPUT, 0, 12));

    public static final Schema SELECTION = object().required("acceptedIds", list(trimmedText().min(1).max(64), 0, 50));

    private AiSchemas() {
    }

    private static Schema operationPlan(Schema operation) {
        return object()
                .required("operations", list(operation, 0, 100))
                .optional("clarificationQuestion", CLARIFICATION);
    }
}

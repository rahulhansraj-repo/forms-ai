package com.formsai.model.form;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record QuestionInput(QuestionType type, String title, String description, boolean required,
                            List<String> options, FormSchema.Scale scale) {

    public QuestionInput {
        description = description == null ? "" : description;
    }
}

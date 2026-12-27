package com.formsai.model.form;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @Type(value = FormOperation.UpdateTitle.class, name = "UPDATE_TITLE"),
        @Type(value = FormOperation.UpdateDescription.class, name = "UPDATE_DESCRIPTION"),
        @Type(value = FormOperation.AddSection.class, name = "ADD_SECTION"),
        @Type(value = FormOperation.UpdateSection.class, name = "UPDATE_SECTION"),
        @Type(value = FormOperation.RemoveSection.class, name = "REMOVE_SECTION"),
        @Type(value = FormOperation.ReorderSection.class, name = "REORDER_SECTION"),
        @Type(value = FormOperation.AddQuestion.class, name = "ADD_QUESTION"),
        @Type(value = FormOperation.UpdateQuestion.class, name = "UPDATE_QUESTION"),
        @Type(value = FormOperation.RemoveQuestion.class, name = "REMOVE_QUESTION"),
        @Type(value = FormOperation.ReorderQuestion.class, name = "REORDER_QUESTION")
})
public sealed interface FormOperation {

    void applyTo(FormEditor form);

    record UpdateTitle(String title) implements FormOperation {
        @Override
        public void applyTo(FormEditor form) {
            form.rename(title);
        }
    }

    record UpdateDescription(String description) implements FormOperation {
        @Override
        public void applyTo(FormEditor form) {
            form.describe(description);
        }
    }

    record AddSection(String title, String description, Long index) implements FormOperation {
        @Override
        public void applyTo(FormEditor form) {
            form.addSection(title, description == null ? "" : description, index);
        }
    }

    record UpdateSection(String sectionId, String title, String description) implements FormOperation {
        @Override
        public void applyTo(FormEditor form) {
            form.updateSection(sectionId, title, description);
        }
    }

    record RemoveSection(String sectionId) implements FormOperation {
        @Override
        public void applyTo(FormEditor form) {
            form.removeSection(sectionId);
        }
    }

    record ReorderSection(String sectionId, Long index) implements FormOperation {
        @Override
        public void applyTo(FormEditor form) {
            form.moveSection(sectionId, index);
        }
    }

    record AddQuestion(QuestionInput question, String sectionId, Long index) implements FormOperation {
        @Override
        public void applyTo(FormEditor form) {
            form.addQuestion(question, sectionId, index);
        }
    }

    record UpdateQuestion(String questionId, QuestionChanges changes) implements FormOperation {
        @Override
        public void applyTo(FormEditor form) {
            form.updateQuestion(questionId, changes);
        }
    }

    record RemoveQuestion(String questionId) implements FormOperation {
        @Override
        public void applyTo(FormEditor form) {
            form.removeQuestion(questionId);
        }
    }

    record ReorderQuestion(String questionId, String sectionId, Long index) implements FormOperation {
        @Override
        public void applyTo(FormEditor form) {
            form.moveQuestion(questionId, sectionId, index);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record QuestionChanges(QuestionType type, String title, String description, Boolean required,
                           List<String> options, FormSchema.Scale scale) {
    }
}

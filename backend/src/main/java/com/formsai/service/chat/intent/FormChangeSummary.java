package com.formsai.service.chat.intent;

import static com.formsai.util.Text.quoted;

import com.formsai.model.form.FormOperation;
import com.formsai.model.form.FormOperation.AddQuestion;
import com.formsai.model.form.FormOperation.AddSection;
import com.formsai.model.form.FormOperation.QuestionChanges;
import com.formsai.model.form.FormOperation.RemoveQuestion;
import com.formsai.model.form.FormOperation.RemoveSection;
import com.formsai.model.form.FormOperation.ReorderQuestion;
import com.formsai.model.form.FormOperation.ReorderSection;
import com.formsai.model.form.FormOperation.UpdateQuestion;
import com.formsai.model.form.FormOperation.UpdateSection;
import com.formsai.model.form.FormOperation.UpdateTitle;
import com.formsai.model.form.FormSchema;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.List;

final class FormChangeSummary {

    private static final String UNTITLED_SECTION = "Untitled section";

    private final FormSchema before;

    FormChangeSummary(FormSchema before) {
        this.before = before;
    }

    List<String> describe(List<FormOperation> operations) {
        return operations.stream().map(this::describe).toList();
    }

    private String describe(FormOperation operation) {
        if (operation instanceof UpdateTitle change) {
            return "Renamed the form to " + quoted(change.title());
        }
        if (operation instanceof AddSection change) {
            return "Added the section " + quoted(change.title() == null || change.title().isEmpty() ? UNTITLED_SECTION : change.title());
        }
        if (operation instanceof UpdateSection change) {
            return "Updated the section " + section(change.sectionId());
        }
        if (operation instanceof RemoveSection change) {
            return "Removed the section " + section(change.sectionId());
        }
        if (operation instanceof ReorderSection change) {
            return "Moved the section " + section(change.sectionId());
        }
        if (operation instanceof AddQuestion change) {
            return "Added " + quoted(change.question().title());
        }
        if (operation instanceof UpdateQuestion change) {
            return describe(questionTitle(change.questionId()), change.changes());
        }
        if (operation instanceof RemoveQuestion change) {
            return "Removed " + question(change.questionId());
        }
        if (operation instanceof ReorderQuestion change) {
            return "Moved " + question(change.questionId());
        }
        return "Updated the form description";
    }

    private static String describe(String title, QuestionChanges changes) {
        String question = quoted(title == null ? "the question" : title);
        List<String> details = new ArrayList<>();
        if (changes.title() != null && !changes.title().equals(title)) {
            details.add("renamed " + question + " to " + quoted(changes.title()));
        }
        if (changes.required() != null) {
            details.add("made " + question + (changes.required() ? " required" : " optional"));
        }
        if (changes.type() != null) {
            details.add("changed " + question + " to " + Text.lower(changes.type().label()));
        }
        if (changes.options() != null) {
            details.add("updated the options for " + question);
        }
        if (changes.description() != null) {
            details.add("updated the description of " + question);
        }
        if (changes.scale() != null) {
            details.add("updated the scale for " + question);
        }
        return Text.capitalize(details.isEmpty() ? "updated " + question : String.join(", ", details));
    }

    private String question(String id) {
        String title = questionTitle(id);
        return quoted(title == null ? "a question" : title);
    }

    private String questionTitle(String id) {
        return before.questions().filter(question -> question.id().equals(id)).map(FormSchema.Question::title).findFirst().orElse(null);
    }

    private String section(String id) {
        return quoted(before.sections().stream().filter(section -> section.id().equals(id)).map(FormSchema.Section::title)
                .filter(title -> !title.isEmpty()).findFirst().orElse(UNTITLED_SECTION));
    }
}

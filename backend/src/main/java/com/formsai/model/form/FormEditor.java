package com.formsai.model.form;

import com.formsai.exception.ValidationException;
import com.formsai.model.form.FormOperation.QuestionChanges;
import com.formsai.model.form.FormSchema.Question;
import com.formsai.model.form.FormSchema.Section;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class FormEditor {

    private String title;
    private String description;
    private final List<Section> sections = new ArrayList<>();

    private record Location(int section, int question) {
    }

    private FormEditor(FormSchema schema) {
        this.title = schema.title();
        this.description = schema.description();
        schema.sections().forEach(section -> sections.add(withQuestions(section, new ArrayList<>(section.questions()))));
    }

    public static FormSchema apply(FormSchema schema, List<FormOperation> operations) {
        FormEditor editor = new FormEditor(schema);
        operations.forEach(operation -> operation.applyTo(editor));
        return new FormSchema(editor.title, editor.description, List.copyOf(editor.sections));
    }

    void rename(String newTitle) {
        title = newTitle;
    }

    void describe(String newDescription) {
        description = newDescription;
    }

    void addSection(String sectionTitle, String sectionDescription, Long index) {
        insert(sections, new Section(Section.newId(), sectionTitle, sectionDescription, new ArrayList<>()), index);
    }

    void updateSection(String sectionId, String newTitle, String newDescription) {
        int position = sectionPosition(sectionId);
        Section section = sections.get(position);
        sections.set(position, new Section(section.id(),
                newTitle == null ? section.title() : newTitle,
                newDescription == null ? section.description() : newDescription,
                section.questions()));
    }

    void removeSection(String sectionId) {
        int position = sectionPosition(sectionId);
        if (sections.size() == 1) {
            throw new ValidationException("A form needs at least one section.");
        }
        sections.remove(position);
    }

    void moveSection(String sectionId, Long index) {
        insert(sections, sections.remove(sectionPosition(sectionId)), index);
    }

    void addQuestion(QuestionInput question, String sectionId, Long index) {
        int section = sectionId == null ? sections.size() - 1 : sectionPosition(sectionId);
        insert(sections.get(section).questions(), Question.create(question), index);
    }

    void updateQuestion(String questionId, QuestionChanges changes) {
        Location location = locate(questionId);
        List<Question> questions = sections.get(location.section()).questions();
        Question current = questions.get(location.question());
        questions.set(location.question(), new Question(current.id(),
                changes.type() == null ? current.type() : changes.type(),
                changes.title() == null ? current.title() : changes.title(),
                changes.description() == null ? current.description() : changes.description(),
                changes.required() == null ? current.required() : changes.required(),
                changes.options() == null ? current.options() : changes.options(),
                changes.scale() == null ? current.scale() : changes.scale()).normalized());
    }

    void removeQuestion(String questionId) {
        Location location = locate(questionId);
        sections.get(location.section()).questions().remove(location.question());
    }

    void moveQuestion(String questionId, String sectionId, Long index) {
        Location location = locate(questionId);
        int target = sectionId == null ? location.section() : sectionPosition(sectionId);
        Question question = sections.get(location.section()).questions().remove(location.question());
        insert(sections.get(target).questions(), question, index);
    }

    private static <T> void insert(List<T> items, T item, Long index) {
        items.add(index == null ? items.size() : (int) Math.min(Math.max(index, 0), items.size()), item);
    }

    private static Section withQuestions(Section section, List<Question> questions) {
        return new Section(section.id(), section.title(), section.description(), questions);
    }

    private int sectionPosition(String sectionId) {
        for (int position = 0; position < sections.size(); position++) {
            if (sections.get(position).id().equals(sectionId)) {
                return position;
            }
        }
        throw new ValidationException("The referenced section does not exist in this form.", Map.of("sectionId", sectionId));
    }

    private Location locate(String questionId) {
        for (int section = 0; section < sections.size(); section++) {
            List<Question> questions = sections.get(section).questions();
            for (int question = 0; question < questions.size(); question++) {
                if (questions.get(question).id().equals(questionId)) {
                    return new Location(section, question);
                }
            }
        }
        throw new ValidationException("The referenced question does not exist in this form.", Map.of("questionId", questionId));
    }
}

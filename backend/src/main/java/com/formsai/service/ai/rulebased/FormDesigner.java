package com.formsai.service.ai.rulebased;

import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormSchema.Question;
import com.formsai.model.form.QuestionInput;
import com.formsai.service.ai.rulebased.FormTopics.Section;
import com.formsai.service.ai.rulebased.FormTopics.Topic;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class FormDesigner {

    private static final Pattern SHORTER = Text.pattern("\\b(fewer|less|simpler|simple|shorter|short|minimal|concise|reduce|smaller|basic)\\b");
    private static final Pattern LONGER = Text.pattern("\\b(more questions|longer|detailed|comprehensive|more detail|expand|bigger|extensive)\\b");
    private static final int MINIMUM_KEPT = 3;
    private static final int ADDED_WHEN_EXPANDING = 3;

    record Blueprint(String title, String description, List<Section> sections) {
    }

    private final FormTopics topics;

    FormDesigner(FormTopics topics) {
        this.topics = topics;
    }

    Blueprint design(String instruction) {
        Topic topic = topics.resolve(List.of(instruction));
        return new Blueprint(topics.titleFor(instruction, topic), topic.description(), topic.sections());
    }

    Blueprint redesign(String instruction, FormSchema basis) {
        if (Text.found(SHORTER, instruction)) {
            return condense(basis);
        }
        if (Text.found(LONGER, instruction)) {
            return expand(basis);
        }
        Topic topic = topics.resolve(List.of(instruction, basis.title()));
        return new Blueprint(basis.title(), basis.description().isEmpty() ? topic.description() : basis.description(),
                topic.sections());
    }

    private Blueprint condense(FormSchema basis) {
        int total = basis.questionCount();
        long required = basis.questions().filter(Question::required).count();
        boolean keepRequiredOnly = required >= MINIMUM_KEPT && required < total;
        int remaining = Math.max(MINIMUM_KEPT, (int) Math.ceil(total * 0.6));
        List<Section> sections = new ArrayList<>();
        for (FormSchema.Section section : basis.sections()) {
            List<QuestionInput> kept = new ArrayList<>();
            for (Question question : section.questions()) {
                if (keepRequiredOnly ? question.required() : remaining-- > 0) {
                    kept.add(withoutId(question));
                }
            }
            if (!kept.isEmpty()) {
                sections.add(new Section(section.title(), section.description(), kept));
            }
        }
        return new Blueprint(basis.title(), basis.description(), sections.isEmpty() ? List.of(new Section("", "", List.of())) : sections);
    }

    private Blueprint expand(FormSchema basis) {
        List<QuestionInput> extras = topics.suggestionsFor(topics.resolve(List.of(basis.title()))).stream()
                .filter(idea -> basis.questions().noneMatch(question -> KeywordMatcher.isSame(idea.title(), question.title())))
                .limit(ADDED_WHEN_EXPANDING).toList();
        List<Section> sections = new ArrayList<>();
        for (FormSchema.Section section : basis.sections()) {
            List<QuestionInput> questions = new ArrayList<>(section.questions().stream().map(FormDesigner::withoutId).toList());
            if (sections.size() == basis.sections().size() - 1) {
                questions.addAll(extras);
            }
            sections.add(new Section(section.title(), section.description(), questions));
        }
        return new Blueprint(basis.title(), basis.description(), sections);
    }

    private static QuestionInput withoutId(Question question) {
        return new QuestionInput(question.type(), question.title(), question.description(), question.required(),
                question.options(), question.scale());
    }
}

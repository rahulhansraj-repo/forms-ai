package com.formsai.service.chat.intent;

import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormVersion;
import com.formsai.model.suggestion.SuggestionSet;
import com.formsai.util.Text;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

final class FormReplies {

    static final String UNCHANGED = "Your draft already matches that, so I didn't create a new version.";
    static final String NOTHING_NEW_TO_SUGGEST = "I don't have any new suggestions beyond what you already have. Tell me more about"
            + " what you want to collect and I'll try again.";
    private static final String PREVIEW_HINT = "Your draft has been updated. Show Preview to review it.";

    private FormReplies() {
    }

    static String created(FormSchema form) {
        return paragraphs(
                "I've created a draft for " + Text.quoted(form.title()) + " with " + size(form) + ".",
                "Show Preview to review and edit it. Nothing is published yet: when it looks right, use Create GForm in the preview"
                        + " to create the actual Google Form.");
    }

    static String regenerated(FormVersion version) {
        FormSchema form = version.schema();
        return paragraphs(
                "I've regenerated " + Text.quoted(form.title()) + " as version " + version.versionNumber() + " with " + size(form) + ".",
                "The previous version is still in the version history. " + PREVIEW_HINT);
    }

    static String modified(List<String> changes, FormVersion version) {
        return paragraphs("Here's what I changed:", bullets(changes), PREVIEW_HINT + " (version " + version.versionNumber() + ")");
    }

    static String createdFromSuggestions(FormSchema form, List<String> titles) {
        return paragraphs(
                "I've created a draft for " + Text.quoted(form.title()) + " with your questions plus these suggestions:",
                bullets(titles),
                "Show Preview to review it. Use Create GForm in the preview when you are ready to publish.");
    }

    static String suggestionsAdded(List<String> titles) {
        return paragraphs("I've added " + Text.plural(titles.size(), "question") + " to your form:", bullets(titles), PREVIEW_HINT);
    }

    static String suggestions(SuggestionSet set) {
        String list = IntStream.range(0, set.suggestions().size()).mapToObj(index -> {
            var question = set.suggestions().get(index).question();
            return (index + 1) + ". " + question.title() + " (" + Text.lower(question.type().label())
                    + (question.required() ? ", required" : "") + ")";
        }).collect(Collectors.joining("\n"));
        return paragraphs(
                "Here are some questions you could add to " + Text.quoted(set.formTitle()) + ":",
                list,
                "Tell me which ones to add, for example \"add 1 and 3\", \"add all of them\" or \"add everything except the last"
                        + " one\". Your draft stays unchanged until you decide.");
    }

    private static String size(FormSchema form) {
        String questions = Text.plural(form.questionCount(), "question");
        int sections = form.sections().size();
        return sections > 1 ? questions + " across " + Text.plural(sections, "section") : questions;
    }

    private static String bullets(List<String> lines) {
        return lines.stream().map(line -> "- " + line).collect(Collectors.joining("\n"));
    }

    private static String paragraphs(String... paragraphs) {
        return String.join("\n\n", paragraphs);
    }
}

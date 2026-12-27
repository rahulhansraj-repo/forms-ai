package com.formsai.service.ai.rulebased;

import com.formsai.model.form.QuestionInput;
import com.formsai.util.Json;
import com.formsai.util.Text;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class FormTopics {

    private static final String RESOURCE = "/form-topics.json";
    private static final Pattern SUBJECT = Text.pattern("\\b(?:create|make|build|generate|design|draft|set up|need|want|prepare)"
            + "\\s+(?:me\\s+)?(?:(?:a|an|the|some)\\s+)?(?:new\\s+)?(?:google\\s+)?(.*?)\\s*"
            + "\\b(?:g?forms?|survey|questionnaire)\\b(?:\\s+for\\s+(?:the\\s+|my\\s+|our\\s+)?([^.?!,]+))?");
    private static final int MAX_SUBJECT_WORDS = 6;
    private static final int MAX_AUDIENCE_WORDS = 4;

    record Section(String title, String description, List<QuestionInput> questions) {
    }

    record Topic(String name, String pattern, String title, String description, List<Section> sections,
                 List<QuestionInput> suggestions) {

        private boolean matches(String text) {
            return Text.found(Text.pattern(pattern), text);
        }
    }

    private record Library(List<Topic> topics, List<QuestionInput> commonSuggestions) {
    }

    private final Library library = load();

    Topic resolve(List<String> texts) {
        List<Topic> topics = library.topics();
        return topics.stream().filter(topic -> texts.stream().anyMatch(topic::matches)).findFirst()
                .orElse(topics.get(topics.size() - 1));
    }

    List<QuestionInput> suggestionsFor(Topic topic) {
        return Stream.concat(topic.suggestions().stream(), library.commonSuggestions().stream()).toList();
    }

    String titleFor(String instruction, Topic topic) {
        Matcher match = Text.match(SUBJECT, instruction);
        String subject = match == null ? "" : Text.trim(match.group(1));
        String audience = match == null || match.group(2) == null ? "" : Text.trim(match.group(2));
        int subjectWords = wordCount(subject);
        if (subjectWords >= 2 && subjectWords <= MAX_SUBJECT_WORDS) {
            return KeywordMatcher.titleCase(subject);
        }
        if (subjectWords != 1) {
            return topic.title();
        }
        String title = KeywordMatcher.titleCase(subject) + " Form";
        return !audience.isEmpty() && wordCount(audience) <= MAX_AUDIENCE_WORDS
                ? title + " for " + KeywordMatcher.titleCase(audience) : title;
    }

    private static int wordCount(String text) {
        return (int) Arrays.stream(text.split("\\s+")).filter(word -> !word.isEmpty()).count();
    }

    private static Library load() {
        try (InputStream resource = FormTopics.class.getResourceAsStream(RESOURCE)) {
            return Json.read(new String(resource.readAllBytes(), StandardCharsets.UTF_8), Library.class);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}

package com.formsai.service.ai.rulebased;

import com.formsai.model.form.FormSchema;
import com.formsai.model.form.QuestionInput;
import com.formsai.model.suggestion.SuggestionSet.Suggestion;
import com.formsai.service.ai.AiContext;
import com.formsai.service.ai.rulebased.FormTopics.Topic;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

final class SuggestionAdvisor {

    private static final int SUGGESTIONS_PER_ROUND = 5;
    private static final int MAX_LISTED_QUESTIONS = 20;
    private static final Pattern EXCLUSION = Text.pattern("\\b(?:but\\s+)?(?:except(?:\\s+for)?|not|skip(?:ping)?|without|excluding"
            + "|leave out|leaving out|minus|apart from)\\b");
    private static final Pattern EVERYTHING = Text.pattern("\\b(all|those|these|them|everything|both|every one|each)\\b");
    private static final Pattern POSITION = Text.pattern("\\b(\\d{1,2})\\b");
    private static final Pattern BULLET = Text.pattern("^\\s*(?:[-*•]|\\d+[.)])\\s+");
    private static final Pattern LIST_SEPARATOR = Text.pattern("\\s*(?:,|;|\\band\\b)\\s*");
    private static final List<Pattern> ORDINALS = Stream.of("first", "second", "third", "fourth", "fifth", "sixth",
            "seventh", "eighth", "ninth", "tenth").map(word -> Text.pattern("\\b" + word + "\\b")).toList();

    record Proposal(String formTitle, List<QuestionInput> baseQuestions, List<QuestionInput> suggestions) {
    }

    record Selection(List<String> acceptedIds) {
    }

    private final FormTopics topics;

    SuggestionAdvisor(FormTopics topics) {
        this.topics = topics;
    }

    Proposal suggest(String instruction, List<String> excludedTitles, AiContext context) {
        FormSchema form = context.currentForm();
        Topic topic = topics.resolve(topicHints(instruction, form, context));
        List<QuestionInput> baseQuestions = form == null ? listedQuestions(instruction) : List.of();
        List<String> known = new ArrayList<>(excludedTitles);
        baseQuestions.forEach(question -> known.add(question.title()));
        List<QuestionInput> suggestions = new ArrayList<>();
        for (QuestionInput idea : topics.suggestionsFor(topic)) {
            if (suggestions.size() < SUGGESTIONS_PER_ROUND && known.stream().noneMatch(title -> KeywordMatcher.isSame(idea.title(), title))) {
                suggestions.add(idea);
                known.add(idea.title());
            }
        }
        return new Proposal(form == null ? topics.titleFor(instruction, topic) : form.title(), baseQuestions, suggestions);
    }

    Selection select(String message, List<Suggestion> suggestions) {
        Matcher exclusion = Text.match(EXCLUSION, message);
        String included = exclusion == null ? message : message.substring(0, exclusion.start());
        String excluded = exclusion == null ? "" : message.substring(exclusion.end());
        List<Suggestion> rejected = referenced(excluded, suggestions);
        List<Suggestion> named = referenced(included, suggestions);
        List<Suggestion> chosen = !named.isEmpty() ? named : Text.found(EVERYTHING, included) ? suggestions : List.of();
        return new Selection(chosen.stream().filter(suggestion -> !rejected.contains(suggestion)).map(Suggestion::id).toList());
    }

    private static List<String> topicHints(String instruction, FormSchema form, AiContext context) {
        List<String> hints = new ArrayList<>();
        hints.add(instruction);
        hints.add(form == null ? "" : form.title());
        for (int index = context.recentTurns().size() - 1; index >= 0; index--) {
            if (context.recentTurns().get(index).fromUser()) {
                hints.add(context.recentTurns().get(index).content());
            }
        }
        return hints;
    }

    private static List<Suggestion> referenced(String text, List<Suggestion> suggestions) {
        if (text.isBlank()) {
            return List.of();
        }
        Set<Integer> positions = new HashSet<>();
        Matcher numbers = POSITION.matcher(text);
        while (numbers.find()) {
            positions.add(Integer.valueOf(numbers.group(1)));
        }
        IntStream.range(0, ORDINALS.size()).filter(index -> Text.found(ORDINALS.get(index), text))
                .forEach(index -> positions.add(index + 1));
        return IntStream.range(0, suggestions.size())
                .filter(index -> positions.contains(index + 1)
                        || KeywordMatcher.mentions(text, suggestions.get(index).question().title()))
                .mapToObj(suggestions::get).toList();
    }

    private static List<QuestionInput> listedQuestions(String instruction) {
        return listedPhrases(instruction).stream().limit(MAX_LISTED_QUESTIONS).map(QuestionPhraseParser::parse)
                .filter(Objects::nonNull).toList();
    }

    private static List<String> listedPhrases(String instruction) {
        List<String> bullets = instruction.lines().filter(line -> Text.found(BULLET, line))
                .map(line -> BULLET.matcher(line).replaceFirst("")).toList();
        if (!bullets.isEmpty()) {
            return bullets;
        }
        int colon = instruction.indexOf(':');
        if (colon < 0) {
            return List.of();
        }
        String sentence = instruction.substring(colon + 1).split("[.?!]", 2)[0];
        return Arrays.stream(LIST_SEPARATOR.split(sentence)).filter(phrase -> !phrase.isBlank()).toList();
    }
}

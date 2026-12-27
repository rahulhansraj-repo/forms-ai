package com.formsai.service.ai.rulebased;

import com.formsai.util.Text;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

final class KeywordMatcher {

    private static final Map<String, String> SYNONYMS = Map.ofEntries(
            Map.entry("mobile", "phone"), Map.entry("cell", "phone"), Map.entry("telephone", "phone"),
            Map.entry("contact", "phone"), Map.entry("mail", "email"), Map.entry("emails", "email"),
            Map.entry("mandatory", "required"), Map.entry("compulsory", "required"), Map.entry("university", "college"),
            Map.entry("institution", "college"), Map.entry("institute", "college"), Map.entry("skill", "skills"),
            Map.entry("shirt", "tshirt"));
    private static final Set<String> STOP_WORDS = Set.of("a", "an", "the", "question", "questions", "field", "fields", "for",
            "of", "to", "about", "your", "their", "my", "our", "please", "it", "this", "that", "and", "or", "with", "on", "in",
            "from", "one", "ones", "number");
    private static final Set<String> SMALL_WORDS = Set.of("of", "and", "or", "the", "for", "to", "a", "an", "in", "on");
    private static final double MINIMUM_SIMILARITY = 0.6;
    private static final double SAME = 0.99;

    private KeywordMatcher() {
    }

    static double similarity(String phrase, String candidate) {
        Set<String> phraseWords = new HashSet<>(keywords(phrase));
        Set<String> candidateWords = new HashSet<>(keywords(candidate));
        if (phraseWords.isEmpty() || candidateWords.isEmpty()) {
            return 0;
        }
        int smaller = Math.min(phraseWords.size(), candidateWords.size());
        int larger = Math.max(phraseWords.size(), candidateWords.size());
        phraseWords.retainAll(candidateWords);
        double shared = phraseWords.size();
        return shared / smaller * 0.8 + shared / larger * 0.2;
    }

    static boolean isSame(String first, String second) {
        return similarity(first, second) >= SAME;
    }

    static <T> T findBest(String phrase, List<T> candidates, Function<T, String> titleOf) {
        T best = null;
        double bestScore = 0;
        for (T candidate : candidates) {
            double score = similarity(phrase, titleOf.apply(candidate));
            if (score > bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        return bestScore >= MINIMUM_SIMILARITY ? best : null;
    }

    static boolean mentions(String text, String title) {
        List<String> titleWords = keywords(title);
        if (titleWords.isEmpty()) {
            return false;
        }
        List<String> textWords = keywords(text);
        double share = (double) titleWords.stream().filter(textWords::contains).count() / titleWords.size();
        return share >= 1 || titleWords.size() > 2 && share >= 0.66;
    }

    static String titleCase(String phrase) {
        String title = Arrays.stream(Text.trim(phrase).split("\\s+"))
                .map(word -> SMALL_WORDS.contains(Text.lower(word)) ? Text.lower(word) : Text.capitalize(word))
                .collect(Collectors.joining(" "));
        return Text.capitalize(title);
    }

    private static List<String> keywords(String text) {
        String normalized = Text.lower(text).replace("e-mail", "email").replaceAll("t-shirt|tee shirt", "tshirt")
                .replaceAll("[^a-z0-9]+", " ").trim();
        if (normalized.isEmpty()) {
            return Collections.emptyList();
        }
        return Arrays.stream(normalized.split(" ")).filter(word -> !STOP_WORDS.contains(word))
                .map(word -> SYNONYMS.getOrDefault(word, word)).toList();
    }
}

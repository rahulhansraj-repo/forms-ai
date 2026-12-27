package com.formsai.util;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class Words {

    private static final Pattern SINGLE_QUOTES = Pattern.compile("[‘’‚‛′´ʼ`]");
    private static final Pattern DOUBLE_QUOTES = Pattern.compile("[“”„‟″]");
    private static final Pattern SPACES = Text.pattern("\\s+");
    private static final Pattern POSSESSIVE = Text.pattern("(?:'s|')$");
    private static final Pattern SURROUNDING_QUOTES = Text.pattern("^[\"']+|[\"']+$");
    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}@.]+");
    private static final Pattern LOOSE_DOTS = Pattern.compile("(?<![\\p{L}\\p{N}])\\.|\\.(?![\\p{L}\\p{N}])");

    private Words() {
    }

    public static String clean(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC);
        normalized = SINGLE_QUOTES.matcher(normalized).replaceAll("'");
        normalized = DOUBLE_QUOTES.matcher(normalized).replaceAll("\"");
        return SPACES.matcher(normalized).replaceAll(" ").trim();
    }

    public static String unquote(String text) {
        return SURROUNDING_QUOTES.matcher(clean(text)).replaceAll("").trim();
    }

    public static String withoutPossessive(String text) {
        return POSSESSIVE.matcher(unquote(text)).replaceFirst("").trim();
    }

    public static String comparable(String text) {
        return Text.lower(unquote(text));
    }

    public static boolean same(String first, String second) {
        return comparable(first).equals(comparable(second));
    }

    public static List<String> of(String text) {
        String separated = SEPARATORS.matcher(comparable(text)).replaceAll(" ");
        return Arrays.stream(LOOSE_DOTS.matcher(separated).replaceAll(" ").split(" ")).filter(word -> !word.isEmpty()).toList();
    }

    public static boolean containsSequence(List<String> words, List<String> wanted) {
        return !wanted.isEmpty() && java.util.Collections.indexOfSubList(words, wanted) >= 0;
    }

    public static Set<String> setOf(String words) {
        return Set.copyOf(Arrays.asList(words.split(" ")));
    }
}

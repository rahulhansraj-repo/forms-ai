package com.formsai.service.sheet.record;

import com.formsai.util.Text;
import com.formsai.util.Words;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

final class HeaderMatcher {

    enum Kind { IDENTIFIER, EMAIL, NAME, OTHER;

        boolean identifies() {
            return this != OTHER;
        }
    }

    private static final List<Set<String>> SYNONYMS = List.of(
            Set.of("phone", "phone number", "phone no", "mobile", "mobile number", "mobile no", "contact", "contact number",
                    "telephone", "cell"),
            Set.of("email", "e mail", "email address", "mail", "email id"),
            Set.of("department", "dept"),
            Set.of("year", "year of study", "study year", "current year"),
            Set.of("college", "college name", "institution", "university"));
    private static final Set<String> CONTACT_WORDS = Set.of("phone", "mobile", "contact", "telephone", "cell");
    private static final Set<String> IDENTIFIER_WORDS = Set.of("id", "code", "roll", "no", "number", "uid", "usn");
    private static final Pattern HYPHENATED_EMAIL = Text.pattern("e-mail");

    private HeaderMatcher() {
    }

    static Integer find(List<String> headers, String field) {
        String target = key(field);
        if (target.isEmpty()) {
            return null;
        }
        List<String> keys = headers.stream().map(HeaderMatcher::key).toList();
        if (keys.contains(target)) {
            return keys.indexOf(target);
        }
        Set<String> synonyms = SYNONYMS.stream().filter(group -> group.contains(target)).findFirst().orElse(Set.of());
        Integer synonym = onlyMatch(keys, index -> synonyms.contains(keys.get(index)));
        if (synonym != null) {
            return synonym;
        }
        List<String> targetWords = List.of(target.split(" "));
        return onlyMatch(keys, index -> {
            List<String> words = List.of(keys.get(index).split(" "));
            return !keys.get(index).isEmpty() && (words.containsAll(targetWords) || targetWords.containsAll(words));
        });
    }

    static Kind kindOf(String header) {
        List<String> words = List.of(key(header).split(" "));
        if (words.contains("email") || words.contains("mail")) {
            return Kind.EMAIL;
        }
        if (words.stream().anyMatch(IDENTIFIER_WORDS::contains) && words.stream().noneMatch(CONTACT_WORDS::contains)) {
            return Kind.IDENTIFIER;
        }
        return words.contains("name") ? Kind.NAME : Kind.OTHER;
    }

    private static String key(String text) {
        return String.join(" ", Words.of(HYPHENATED_EMAIL.matcher(text).replaceAll("email")));
    }

    private static Integer onlyMatch(List<String> keys, IntPredicate matches) {
        int[] found = IntStream.range(0, keys.size()).filter(matches).toArray();
        return found.length == 1 ? found[0] : null;
    }
}

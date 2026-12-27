package com.formsai.service.sheet.record;

import com.formsai.model.sheet.RecordMemory;
import com.formsai.model.sheet.RecordRequest;
import com.formsai.model.sheet.RecordRequest.Change;
import com.formsai.model.sheet.RecordRequest.Subject;
import com.formsai.model.sheet.RecordRequest.SubjectKind;
import com.formsai.util.Text;
import com.formsai.util.Words;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RecordRequestParser {

    private static final String VERBS = "(?:change|update|set|make|edit|correct|fix|modify)";
    private static final Pattern WITH_VALUE = Text.pattern(
            "^(?:please\\s+)?" + VERBS + "\\s+(.+?)\\s+(?:from\\s+(.+?)\\s+)?(?:to|as|into|=)\\s+(.+?)[.!]*$");
    private static final Pattern WITHOUT_VALUE = Text.pattern("^(?:please\\s+)?" + VERBS + "\\s+(.+?)[.!?]*$");
    private static final Pattern POSSESSIVE_SUBJECT = Text.pattern("^(.+?)'s?\\s+(.+)$");
    private static final Pattern OF_SUBJECT = Text.pattern("^(?:the\\s+)?(.+?)\\s+of\\s+(.+)$");
    private static final Pattern PRONOUN_SUBJECT = Text.pattern("^(his|her|their|its)\\s+(.+)$");
    private static final Pattern ROW_ENTITY = Text.pattern("^row\\s+(?:number\\s+)?(\\d{1,7})$");
    private static final Pattern ROW_STATEMENT = Text.pattern("^(?:(?:it|he|she|they)(?:'s|\\s+is|\\s+are)\\s+|(?:use|try)\\s+)?"
            + "(?:in\\s+|on\\s+)?row\\s+(?:number\\s+)?(\\d{1,7})$");
    private static final Pattern VALUE_STATEMENT = Text.pattern("^(?:(?:his|her|their|its|it's|the)\\s+|.+?'s?\\s+)?"
            + "(.+?)\\s+(?:is|=|:)\\s+[\"']?([^\\s\"']+)[\"']?$");
    private static final Pattern FIELD_SUFFIX = Text.pattern("\\s+(?:column|field|value)$");
    private static final Pattern DETERMINER = Text.pattern("^(?:the|this|that|these|those|a|an|my|our|your|all|every|each|some"
            + "|any|another|other|new|first|last)\\b");
    private static final Set<String> PRONOUNS = Words.setOf("his her their its him them he she they it");
    private static final int MAX_ENTITY_WORDS = 6;
    private static final int MAX_FIELD_WORDS = 4;

    private record Target(Subject subject, String field) {
    }

    private RecordRequestParser() {
    }

    public static boolean isRecordRequest(String message, List<String> headers, RecordMemory memory, boolean hasFormDraft) {
        boolean recordKnown = memory != null && (memory.subject() != null || memory.pending() != null);
        if (recordKnown && parseIdentifier(message, headers) != null) {
            return true;
        }
        RecordRequest request = parse(message, headers);
        if (request == null) {
            return false;
        }
        if (request.subject().kind() == SubjectKind.PRONOUN) {
            return recordKnown;
        }
        return !hasFormDraft || request.columns().stream().allMatch(column -> HeaderMatcher.find(headers, column) != null);
    }

    static RecordRequest parse(String message, List<String> headers) {
        String text = Words.clean(message);
        Matcher withValue = Text.match(WITH_VALUE, text);
        Matcher match = withValue != null ? withValue : Text.match(WITHOUT_VALUE, text);
        Target target = match == null ? null : target(match.group(1), headers);
        if (target == null) {
            return null;
        }
        String from = withValue == null || withValue.group(2) == null ? "" : Words.unquote(withValue.group(2));
        String value = withValue == null ? null : Words.unquote(withValue.group(3));
        if (value != null && value.isEmpty()) {
            return null;
        }
        return RecordRequest.update(null, target.subject(),
                List.of(new Change(target.field(), value, from.isEmpty() ? null : from)));
    }

    static Subject parseIdentifier(String message, List<String> headers) {
        String text = Words.clean(message).replaceAll("[.!]+$", "");
        Matcher row = Text.match(ROW_STATEMENT, text);
        if (row != null) {
            return Subject.ofRow(Integer.parseInt(row.group(1)));
        }
        Matcher statement = Text.match(VALUE_STATEMENT, text);
        Integer column = statement == null ? null : HeaderMatcher.find(headers, statement.group(1));
        if (column == null || !HeaderMatcher.kindOf(headers.get(column)).identifies()) {
            return null;
        }
        return Subject.ofValue(headers.get(column), statement.group(2));
    }

    static Subject subjectFor(String value, String column) {
        Matcher row = Text.match(ROW_ENTITY, Words.clean(value));
        if (row != null) {
            return Subject.ofRow(Integer.parseInt(row.group(1)));
        }
        return PRONOUNS.contains(Words.comparable(value))
                ? Subject.ofPronoun()
                : Subject.ofValue(column, Words.withoutPossessive(value));
    }

    private static Target target(String text, List<String> headers) {
        Matcher pronoun = Text.match(PRONOUN_SUBJECT, text);
        if (pronoun != null) {
            String field = field(pronoun.group(2));
            return field == null ? null : new Target(Subject.ofPronoun(), field);
        }
        Matcher possessive = Text.match(POSSESSIVE_SUBJECT, text);
        if (possessive != null) {
            return target(possessive.group(1), possessive.group(2), headers, false);
        }
        Matcher of = Text.match(OF_SUBJECT, text);
        Target target = of == null ? null : target(of.group(2), of.group(1), headers, true);
        List<String> words = List.of(text.split(" "));
        for (int size = Math.min(MAX_FIELD_WORDS, words.size() - 1); size >= 1 && target == null; size--) {
            int split = words.size() - size;
            target = target(String.join(" ", words.subList(0, split)), String.join(" ", words.subList(split, words.size())),
                    headers, true);
        }
        return target;
    }

    private static Target target(String entityText, String fieldText, List<String> headers, boolean requireKnownColumn) {
        String field = field(fieldText);
        String entity = Words.withoutPossessive(entityText);
        if (field == null || entity.isEmpty() || Text.found(DETERMINER, entity) || wordCount(entity) > MAX_ENTITY_WORDS) {
            return null;
        }
        if (requireKnownColumn && HeaderMatcher.find(headers, field) == null) {
            return null;
        }
        return new Target(subjectFor(entity, null), field);
    }

    private static String field(String text) {
        String field = Text.trim(FIELD_SUFFIX.matcher(Words.unquote(text)).replaceFirst(""));
        return field.isEmpty() || wordCount(field) > MAX_FIELD_WORDS ? null : field;
    }

    private static int wordCount(String text) {
        return text.split(" ").length;
    }
}

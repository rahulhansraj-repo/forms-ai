package com.formsai.service.ai.rulebased;

import com.formsai.model.form.QuestionInput;
import com.formsai.model.form.QuestionType;
import com.formsai.util.Text;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class QuestionPhraseParser {

    private static final Map<Pattern, QuestionType> TYPES = new LinkedHashMap<>();
    private static final Map<Pattern, List<String>> DEFAULT_OPTIONS = new LinkedHashMap<>();

    static {
        TYPES.put(Text.pattern("\\b(drop[- ]?down|select (box|menu))\\b"), QuestionType.DROPDOWN);
        TYPES.put(Text.pattern("\\b(multiple[- ]choice|radio( buttons?)?|single[- ]choice)\\b"), QuestionType.MULTIPLE_CHOICE);
        TYPES.put(Text.pattern("\\b(check ?box(es)?|multi[- ]?select|tick ?box(es)?)\\b"), QuestionType.CHECKBOXES);
        TYPES.put(Text.pattern("\\b(paragraph|long (answer|text|response))\\b"), QuestionType.PARAGRAPH);
        TYPES.put(Text.pattern("\\b(linear scale|rating|scale|rate)\\b"), QuestionType.LINEAR_SCALE);
        TYPES.put(Text.pattern("\\b(date of birth|birth ?date|birthday|date)\\b"), QuestionType.DATE);
        TYPES.put(Text.pattern("\\b(time slot|preferred time|what time|time question|arrival time)\\b"), QuestionType.TIME);
        TYPES.put(Text.pattern("\\bshort (answer|text)\\b"), QuestionType.SHORT_ANSWER);

        DEFAULT_OPTIONS.put(Text.pattern("\\byear of study|study year|current year|academic year\\b"),
                List.of("1st Year", "2nd Year", "3rd Year", "4th Year", "Postgraduate"));
        DEFAULT_OPTIONS.put(Text.pattern("\\b(t-?shirt|tshirt|shirt) size\\b"), List.of("XS", "S", "M", "L", "XL", "XXL"));
        DEFAULT_OPTIONS.put(Text.pattern("\\bteam size\\b"), List.of("1", "2", "3", "4"));
        DEFAULT_OPTIONS.put(Text.pattern("\\bgender\\b"), List.of("Female", "Male", "Non-binary", "Prefer not to say"));
        DEFAULT_OPTIONS.put(Text.pattern("\\b(department|branch|major)\\b"),
                List.of("Computer Science", "Electronics", "Mechanical", "Civil", "Other"));
        DEFAULT_OPTIONS.put(Text.pattern("^(do|are|have|will|would|can|did|is) "), List.of("Yes", "No"));
    }

    private static final Pattern TYPE_WORDS = Text.pattern("\\b(drop[- ]?down|select (box|menu)|multiple[- ]choice"
            + "|radio( buttons?)?|single[- ]choice|check ?box(es)?|multi[- ]?select|tick ?box(es)?|paragraph"
            + "|long (answer|text|response)|linear scale|short (answer|text)|text field|text box|question|field|input|menu|list)\\b");
    private static final Pattern LEADING_FILLER = Text.pattern("^(?:(?:a|an|the|new|another|one|some|optional|required|mandatory)"
            + "\\s+)*(?:(?:for|about|asking(?: for| about)?|to (?:collect|ask(?: for)?|capture)|called|named|titled|on|regarding)\\s+)?");
    private static final Pattern TRAILING_FILLER =
            Text.pattern("\\s+(?:to|in|into|on|at)\\s+(?:the\\s+)?(?:form|draft|end|bottom|top)\\b.*$");
    private static final Pattern REQUIREMENT_WORDS = Text.pattern("\\b(?:that is |which is |and make it |make it |as )?"
            + "(?:required|mandatory|compulsory|optional|not required)\\b");
    private static final Pattern EDGE_PUNCTUATION = Text.pattern("^[\\s,:;-]+|[\\s,:;.!?-]+$");
    private static final List<Pattern> OPTION_LISTS = List.of(
            Text.pattern(",?\\s*(?:with|having)\\s+(?:the\\s+)?(?:options?|choices?)\\s*(?:of|like|:)?\\s*(.+)$"),
            Text.pattern("\\s*\\(([^)]*[,/][^)]*)\\)\\s*$"));
    private static final Pattern OPTION_SEPARATOR = Text.pattern("\\s*(?:,|/|;|\\bor\\b|\\band\\b)\\s*");
    private static final Pattern REQUIRED = Text.pattern("\\b(required|mandatory|compulsory)\\b");
    private static final Pattern OPTIONAL = Text.pattern("\\b(not required|optional)\\b");
    private static final Pattern EMAIL = Text.pattern("\\bemail\\b");

    private QuestionPhraseParser() {
    }

    static QuestionInput parse(String phrase) {
        String remainder = phrase;
        List<String> options = List.of();
        for (Pattern pattern : OPTION_LISTS) {
            Matcher match = Text.match(pattern, phrase);
            if (match != null && options.isEmpty()) {
                options = splitOptions(match.group(1));
                remainder = options.isEmpty() ? phrase : phrase.substring(0, match.start());
            }
        }
        String title = title(remainder);
        if (title.isEmpty()) {
            return null;
        }
        QuestionType type = typeOf(phrase, title);
        boolean required = Text.found(REQUIRED, phrase) && !Text.found(OPTIONAL, phrase);
        List<String> choices = !type.isChoice() ? null : options.isEmpty() ? defaultOptions(title) : options;
        return new QuestionInput(type, title, null, required, choices, null);
    }

    static List<String> defaultOptions(String title) {
        return DEFAULT_OPTIONS.entrySet().stream().filter(entry -> Text.found(entry.getKey(), title))
                .map(Map.Entry::getValue).findFirst().orElse(List.of("Option 1", "Option 2", "Option 3"));
    }

    private static QuestionType typeOf(String phrase, String title) {
        return TYPES.entrySet().stream().filter(entry -> Text.found(entry.getKey(), phrase)).map(Map.Entry::getValue).findFirst()
                .orElse(Text.found(EMAIL, title) ? QuestionType.EMAIL : QuestionType.SHORT_ANSWER);
    }

    private static String title(String phrase) {
        String title = REQUIREMENT_WORDS.matcher(phrase).replaceAll(" ");
        title = TYPE_WORDS.matcher(title).replaceAll(" ");
        title = TRAILING_FILLER.matcher(title).replaceFirst("");
        title = Text.trim(title.replaceAll("\\s+", " "));
        title = LEADING_FILLER.matcher(title).replaceFirst("");
        title = EDGE_PUNCTUATION.matcher(title).replaceAll("");
        return title.isEmpty() ? "" : KeywordMatcher.titleCase(title);
    }

    private static List<String> splitOptions(String list) {
        return Arrays.stream(OPTION_SEPARATOR.split(list)).map(option -> Text.trim(option.replaceAll("[.!?]+$", "")))
                .filter(option -> !option.isEmpty()).map(KeywordMatcher::titleCase).toList();
    }
}

package com.formsai.service.sheet.record;

import com.formsai.model.sheet.RecordRequest;
import com.formsai.model.sheet.RecordRequest.Subject;
import com.formsai.service.sheet.record.HeaderMatcher.Kind;
import com.formsai.util.Text;
import com.formsai.util.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

public final class RecordQuestionParser {

    private static final List<Pattern> NOT_ABOUT_ONE_RECORD = List.of(
            Text.pattern("\\b(?:\\d+|one|two|three|four|five|six|seven|eight|nine|ten)\\s+(?:data\\s+)?rows\\b"),
            Text.pattern("\\b(?:first|last|top|bottom|next|previous|second|third)\\s+(?:\\d+\\s+)?(?:data\\s+)?rows?\\b"),
            Text.pattern("\\brows\\b"),
            Text.pattern("\\bcolumns?\\b"),
            Text.pattern("\\b(?:all|every|everything|everyone|everybody|each)\\b"),
            Text.pattern("\\b(?:entire|whole|full|complete)\\s+(?:sheet|spreadsheet|tab|data|table|list|file)\\b"),
            Text.pattern("\\b(?:summar\\w*|analy[sz]\\w*|overview|insights?|statistics|stats|average|total|count|how\\s+many"
                    + "|how\\s+much|highest|lowest|sort\\w*|filter\\w*|compar\\w*)\\b"),
            Text.pattern("\\b(?:tabs|headers?|structure)\\b"),
            Text.pattern("\\b[a-z]{1,3}\\d+:[a-z]{1,3}\\d*\\b"),
            Text.pattern("\\b(?:forms?|g-?forms?|questions?|sections?|drafts?|survey|quiz|preview|publish\\w*|options?)\\b"),
            Text.pattern("\\b(?:change|update|set|edit|modify|correct|fix|add|delete|remove|clear|rename|insert|write|put|make"
                    + "|move|replace|create|append|format|bold|resize|freeze)\\b"));
    private static final Pattern CLAUSE_BREAK = Text.pattern("\\s*(?:,|;|&|\\band\\b|\\bthen\\b|\\balso\\b)\\s*");
    private static final Pattern TOKEN = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}@._+-]*(?:'s?)?");
    private static final Pattern POSSESSIVE_END = Text.pattern("'s?$");
    private static final Pattern ROW_NUMBER = Pattern.compile("\\d{1,7}");
    private static final Pattern SHORT_LOWERCASE_WORD = Pattern.compile("\\p{Ll}{1,3}");
    private static final Pattern DIGIT_OR_AT = Pattern.compile("[\\d@]");

    private static final Set<String> VERBS = Words.setOf("find show get give display fetch search lookup look tell read pull check"
            + " see open view print bring what whats who whos which where locate return");
    private static final Set<String> STRONG_VERBS = Words.setOf("find search lookup look who whos locate about");
    private static final List<String> FUZZY_VERBS = List.of("find", "show", "give", "fetch", "search", "display", "lookup", "tell");
    private static final Set<String> RECORD_NOUNS =
            Words.setOf("row record details detail info information entry profile data");
    private static final List<String> FUZZY_NOUNS = List.of("details", "detail", "record", "entry", "profile", "information");
    private static final Set<String> REFERENCES =
            Words.setOf("his her their its him them he she they it that this those these same");
    private static final Set<String> CONTRACTIONS =
            Words.setOf("it that what who he she there here where how let");
    private static final Set<String> FILLERS = Words.setOf("a an the me us my our i you your please pls plz kindly can could would"
            + " will do does did is are was were be been of for to in on at from by with about just only now want need know like"
            + " full whole complete sheet spreadsheet tab table student person someone somebody anyone unknown random any some"
            + " named called value values something anything stuff result results content contents more rest again here there"
            + " whose has have had got up out hey hi hello thanks thank ok okay quickly quick exactly exact or alone single"
            + " specific particular separately individually own solely matching matches match corresponding related");
    private static final Set<String> WORDS_BEFORE_U = Words.setOf("can could would will do did thank");
    private static final int MAX_CLAUSES = 4;
    private static final int MAX_ENTITY_WORDS = 6;
    private static final int MAX_FIELD_WORDS = 4;

    private record Token(String text, String key, boolean possessive) {

        private boolean isNoise() {
            return FILLERS.contains(key) || VERBS.contains(key) || RECORD_NOUNS.contains(key) || REFERENCES.contains(key);
        }
    }

    private RecordQuestionParser() {
    }

    public static boolean isRecordQuestion(String message, List<String> headers, List<String> tabTitles) {
        return parse(message, headers, tabTitles) != null;
    }

    static RecordRequest parse(String message, List<String> headers, List<String> tabTitles) {
        String cleaned = Words.clean(message).replaceAll("[?!.]+$", "");
        if (NOT_ABOUT_ONE_RECORD.stream().anyMatch(pattern -> Text.found(pattern, cleaned))) {
            return null;
        }
        List<String> clauses = List.of(CLAUSE_BREAK.split(cleaned)).stream().filter(clause -> !clause.isBlank()).toList();
        if (clauses.isEmpty() || clauses.size() > MAX_CLAUSES) {
            return null;
        }
        List<List<String>> tabNames = tabTitles.stream().map(Words::of).filter(words -> !words.isEmpty()).toList();
        Subject subject = null;
        List<String> fields = new ArrayList<>();
        boolean confident = false;
        boolean asksForSomething = false;
        boolean refersBack = false;
        boolean mentionsRecord = false;
        for (String text : clauses) {
            Clause clause = new Clause(text, headers, tabNames, subject != null);
            if (clause.subject != null) {
                if (subject != null && !subject.sameAs(clause.subject)) {
                    return null;
                }
                subject = clause.subject;
            }
            clause.fields.stream().filter(field -> fields.stream().noneMatch(known -> Words.same(known, field)))
                    .forEach(fields::add);
            confident |= clause.strongSignal;
            asksForSomething |= clause.strongSignal || clause.weakSignal;
            refersBack |= clause.refersBack;
            mentionsRecord |= clause.mentionsRecord;
        }
        if (subject == null && refersBack && (!fields.isEmpty() || mentionsRecord)) {
            subject = Subject.ofPronoun();
        }
        if (subject == null || !asksForSomething) {
            return null;
        }
        if (!confident && !(subject.namesValue() && looksLikeRecordValue(subject.value()))) {
            return null;
        }
        return RecordRequest.question(subject, fields, confident);
    }

    private static boolean looksLikeRecordValue(String value) {
        return Text.found(DIGIT_OR_AT, value) || value.contains(" ") || Character.isUpperCase(value.codePointAt(0));
    }

    private static final class Clause {

        private final List<Token> tokens;
        private final boolean[] used;
        private final List<String> headers;
        private final List<String> fields = new ArrayList<>();
        private Subject subject;
        private boolean strongSignal;
        private boolean weakSignal;
        private boolean refersBack;
        private boolean mentionsRecord;

        private Clause(String text, List<String> headers, List<List<String>> tabNames, boolean subjectKnown) {
            this.tokens = tokenize(text);
            this.used = new boolean[tokens.size()];
            this.headers = headers;
            readRowNumber();
            tabNames.forEach(this::crossOffTabName);
            readColumns();
            readPossessive();
            readSignals();
            readRemainingWords(subjectKnown);
        }

        private void readRowNumber() {
            for (int index = 0; index + 1 < tokens.size(); index++) {
                String next = tokens.get(index + 1).key();
                if (tokens.get(index).key().equals("row") && ROW_NUMBER.matcher(next).matches()) {
                    subject = Subject.ofRow(Integer.parseInt(next));
                    used[index] = true;
                    used[index + 1] = true;
                    strongSignal = true;
                }
            }
        }

        private void crossOffTabName(List<String> name) {
            for (int start = 0; start + name.size() <= tokens.size(); start++) {
                int first = start;
                boolean matches = IntStream.range(0, name.size()).allMatch(offset ->
                        !used[first + offset] && tokens.get(first + offset).key().equals(name.get(offset)));
                if (matches) {
                    markUsed(IntStream.range(start, start + name.size()).boxed().toList());
                }
            }
        }

        private void readColumns() {
            for (int start = 0; start < tokens.size(); start++) {
                for (int size = Math.min(MAX_FIELD_WORDS, tokens.size() - start); size >= 1; size--) {
                    if (readColumn(start, size)) {
                        start += size - 1;
                        break;
                    }
                }
            }
        }

        private boolean readColumn(int start, int size) {
            List<Integer> window = IntStream.range(start, start + size).boxed().toList();
            if (window.stream().anyMatch(index -> used[index]) || window.stream().allMatch(index -> tokens.get(index).isNoise())) {
                return false;
            }
            String text = textOf(window);
            Integer column = matchColumn(text);
            if (column == null) {
                return false;
            }
            Kind kind = HeaderMatcher.kindOf(headers.get(column));
            List<Integer> value = kind.identifies() ? valueAfter(start + size, kind) : List.of();
            if (value.isEmpty()) {
                fields.add(text);
            } else {
                subject = Subject.ofValue(headers.get(column), textOf(value));
                markUsed(value);
            }
            markUsed(window);
            strongSignal = true;
            return true;
        }

        private List<Integer> valueAfter(int from, Kind kind) {
            int maxWords = kind == Kind.NAME ? MAX_ENTITY_WORDS : 1;
            List<Integer> value = new ArrayList<>();
            for (int index = from; index < tokens.size() && value.size() < maxWords && isUnexplained(index); index++) {
                value.add(index);
            }
            boolean plausible = !value.isEmpty()
                    && (kind == Kind.NAME || Text.found(DIGIT_OR_AT, tokens.get(value.get(0)).text()));
            return plausible ? value : List.of();
        }

        private Integer matchColumn(String text) {
            Integer column = HeaderMatcher.find(headers, text);
            if (column == null) {
                return null;
            }
            List<String> words = Words.of(text);
            List<String> headerWords = Words.of(headers.get(column));
            boolean partOfHeader = headerWords.containsAll(words);
            boolean synonym = words.size() <= 2 && words.stream().noneMatch(headerWords::contains);
            return partOfHeader || synonym ? column : null;
        }

        private void readPossessive() {
            int possessive = IntStream.range(0, tokens.size())
                    .filter(index -> tokens.get(index).possessive() && !used[index]).findFirst().orElse(-1);
            if (possessive < 0 || subject != null) {
                return;
            }
            List<Integer> owner = unexplained(0, possessive + 1);
            List<Integer> after = unexplained(possessive + 1, tokens.size());
            if (owner.isEmpty()) {
                return;
            }
            subject = Subject.ofValue(null, textOf(owner));
            strongSignal = true;
            markUsed(owner);
            markUsed(after);
            if (!after.isEmpty() && after.size() <= MAX_FIELD_WORDS) {
                fields.add(textOf(after));
            }
        }

        private void readSignals() {
            for (Token token : tokens) {
                refersBack |= REFERENCES.contains(token.key());
                mentionsRecord |= RECORD_NOUNS.contains(token.key());
                strongSignal |= STRONG_VERBS.contains(token.key()) || RECORD_NOUNS.contains(token.key());
                weakSignal |= VERBS.contains(token.key());
            }
        }

        private void readRemainingWords(boolean subjectKnown) {
            List<Integer> entity = unexplained(0, tokens.size());
            boolean onlySmallWords = entity.stream()
                    .allMatch(index -> SHORT_LOWERCASE_WORD.matcher(tokens.get(index).text()).matches());
            if (subject != null || entity.isEmpty() || entity.size() > MAX_ENTITY_WORDS
                    || (subjectKnown || refersBack) && onlySmallWords) {
                return;
            }
            subject = Subject.ofValue(null, textOf(entity));
        }

        private boolean isUnexplained(int index) {
            return !used[index] && !tokens.get(index).isNoise();
        }

        private List<Integer> unexplained(int from, int to) {
            return IntStream.range(from, to).filter(this::isUnexplained).boxed().toList();
        }

        private void markUsed(List<Integer> indexes) {
            indexes.forEach(index -> used[index] = true);
        }

        private String textOf(List<Integer> indexes) {
            return String.join(" ", indexes.stream().map(index -> tokens.get(index).text()).toList());
        }

        private static List<Token> tokenize(String clause) {
            List<Token> tokens = new ArrayList<>();
            Matcher matcher = TOKEN.matcher(clause);
            while (matcher.find()) {
                boolean possessive = Text.found(POSSESSIVE_END, matcher.group());
                String text = POSSESSIVE_END.matcher(matcher.group()).replaceFirst("").replaceAll("[._+-]+$", "");
                if (!text.isEmpty()) {
                    String key = keyFor(text, tokens);
                    tokens.add(new Token(text, key,
                            possessive && !CONTRACTIONS.contains(key) && !REFERENCES.contains(key)));
                }
            }
            return tokens;
        }

        private static String keyFor(String text, List<Token> before) {
            String lowered = Text.lower(text);
            if (lowered.equals("u") && !before.isEmpty() && WORDS_BEFORE_U.contains(before.get(before.size() - 1).key())) {
                return "you";
            }
            if (!lowered.equals(text)) {
                return lowered;
            }
            String key = lowered;
            if (key.length() >= 3 && !VERBS.contains(key) && before.stream().allMatch(Token::isNoise)) {
                key = closest(key, FUZZY_VERBS);
            }
            if (key.length() >= 5 && !RECORD_NOUNS.contains(key)) {
                key = closest(key, FUZZY_NOUNS);
            }
            return key;
        }

        private static String closest(String word, List<String> candidates) {
            return candidates.stream().filter(candidate -> editDistance(word, candidate) <= 1).findFirst().orElse(word);
        }
    }

    private static int editDistance(String first, String second) {
        int[][] distance = new int[first.length() + 1][second.length() + 1];
        for (int row = 0; row <= first.length(); row++) {
            for (int column = 0; column <= second.length(); column++) {
                if (row == 0 || column == 0) {
                    distance[row][column] = row + column;
                    continue;
                }
                int cost = first.charAt(row - 1) == second.charAt(column - 1) ? 0 : 1;
                int best = Math.min(Math.min(distance[row - 1][column], distance[row][column - 1]) + 1,
                        distance[row - 1][column - 1] + cost);
                boolean swapped = row > 1 && column > 1 && first.charAt(row - 1) == second.charAt(column - 2)
                        && first.charAt(row - 2) == second.charAt(column - 1);
                distance[row][column] = swapped ? Math.min(best, distance[row - 2][column - 2] + 1) : best;
            }
        }
        return distance[first.length()][second.length()];
    }
}

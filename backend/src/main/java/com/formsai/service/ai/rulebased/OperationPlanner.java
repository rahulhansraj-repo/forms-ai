package com.formsai.service.ai.rulebased;

import com.formsai.model.form.FormOperation;
import com.formsai.model.form.FormOperation.QuestionChanges;
import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormSchema.Question;
import com.formsai.model.form.FormSchema.Section;
import com.formsai.model.form.QuestionInput;
import com.formsai.model.form.QuestionType;
import com.formsai.util.Text;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class OperationPlanner {

    private static final Pattern CLAUSE_SEPARATOR = Text.pattern("\\s*(?:[;\\n]+|\\.\\s+|,?\\s+(?:and|then|also)\\s+(?=(?:add|remove"
            + "|delete|drop|make|change|rename|set|move|mark|turn|put|include|insert|update|replace|get rid of)\\b))\\s*");
    private static final Pattern TARGET_SEPARATOR = Text.pattern("\\s*(?:,|\\band\\b|&)\\s*");
    private static final Pattern OPTION_SEPARATOR = Text.pattern("\\s*(?:,|/|;|\\bor\\b|\\band\\b)\\s*");
    private static final Pattern QUOTES = Text.pattern("^[\"“'‘]+|[\"”'’.!?]+$");

    private static final Pattern CHANGE_TITLE =
            Text.pattern("\\b(?:change|rename|update|set)\\s+(?:the\\s+)?(?:form(?:'s)?\\s+)?title(?:\\s+of the form)?\\s+(?:to|as)\\s+(.+)$");
    private static final Pattern NAME_FORM = Text.pattern("\\b(?:call|rename|title)\\s+(?:the\\s+)?form\\s+(?:to\\s+)?(.+)$");
    private static final Pattern CHANGE_TITLE_WITHOUT_VALUE =
            Text.pattern("\\b(?:change|rename|update)\\s+(?:the\\s+)?(?:form\\s+)?title\\b");
    private static final Pattern CHANGE_DESCRIPTION =
            Text.pattern("\\b(?:change|update|set)\\s+(?:the\\s+)?(?:form\\s+)?description\\s+(?:to|as)\\s+(.+)$");
    private static final Pattern ADD_SECTION =
            Text.pattern("\\badd\\s+(?:a\\s+|an\\s+)?(?:new\\s+)?section\\s*(?:called|named|titled|for|about)?\\s*(.*)$");
    private static final Pattern REMOVE_SECTION = Text.pattern("\\b(?:remove|delete|drop)\\s+(?:the\\s+)?(.+?)\\s+section\\b");
    private static final Pattern SET_REQUIREMENT = Text.pattern("\\b(?:make|mark|set)\\s+(?:the\\s+)?(.+?)\\s+"
            + "(?:questions?\\s+|fields?\\s+)?(?:as\\s+)?(required|mandatory|compulsory|optional|not required)$");
    private static final Pattern STATE_REQUIREMENT = Text.pattern("^(?:the\\s+)?(.+?)\\s+(?:should|must|needs to|has to)\\s+be\\s+"
            + "(required|mandatory|compulsory|optional)$");
    private static final Pattern OPTIONAL = Text.pattern("optional|not required");
    private static final Pattern EVERY_QUESTION = Text.pattern("^(all|every|each)\\b");
    private static final Pattern REMOVE_QUESTION = Text.pattern("\\b(?:remove|delete|drop|get rid of|take out|exclude)\\s+(?:the\\s+)?"
            + "(.+?)(?:\\s+(?:questions?|fields?))?(?:\\s+from\\s+the\\s+form)?$");
    private static final Pattern SET_OPTIONS = Text.pattern("\\b(?:set|change|update|make)\\s+(?:the\\s+)?(?:options|choices)\\s+"
            + "(?:for|of|in)\\s+(?:the\\s+)?(.+?)\\s+(?:to|as)\\s+(.+)$");
    private static final Pattern RENAME_OR_RETYPE = Text.pattern("\\b(?:rename|change|turn|convert|make)\\s+(?:the\\s+)?(.+?)\\s+"
            + "(?:question\\s+|field\\s+)?(?:to|into)\\s+(.+)$");
    private static final Pattern MOVE_TO_EDGE = Text.pattern("\\bmove\\s+(?:the\\s+)?(.+?)\\s+(?:question\\s+)?to\\s+(?:the\\s+)?"
            + "(top|beginning|start|bottom|end)\\b");
    private static final Pattern TOP = Text.pattern("top|beginning|start");
    private static final Pattern MOVE_NEXT_TO =
            Text.pattern("\\bmove\\s+(?:the\\s+)?(.+?)\\s+(after|below|before|above)\\s+(?:the\\s+)?(.+)$");
    private static final Pattern AFTER = Text.pattern("after|below");
    private static final Pattern ADD_QUESTION = Text.pattern("\\b(?:add|include|insert|put|ask for|ask about)\\s+(.+)$");
    private static final Pattern TARGET_SECTION = Text.pattern("\\s+(?:to|in|into)\\s+(?:the\\s+)?(.+?)\\s+section$");

    private static final Map<Pattern, QuestionType> TYPE_NAMES = new LinkedHashMap<>();

    static {
        TYPE_NAMES.put(Text.pattern("^(a |an )?(drop[- ]?down)( question| menu)?$"), QuestionType.DROPDOWN);
        TYPE_NAMES.put(Text.pattern("^(a |an )?(multiple[- ]choice|radio)( question)?$"), QuestionType.MULTIPLE_CHOICE);
        TYPE_NAMES.put(Text.pattern("^(a |an )?(check ?box(es)?)( question)?$"), QuestionType.CHECKBOXES);
        TYPE_NAMES.put(Text.pattern("^(a |an )?(paragraph|long answer)( question)?$"), QuestionType.PARAGRAPH);
        TYPE_NAMES.put(Text.pattern("^(a |an )?(short answer|short text|text)( question)?$"), QuestionType.SHORT_ANSWER);
        TYPE_NAMES.put(Text.pattern("^(a |an )?(email)( question| field)?$"), QuestionType.EMAIL);
        TYPE_NAMES.put(Text.pattern("^(a |an )?(date)( question| field)?$"), QuestionType.DATE);
        TYPE_NAMES.put(Text.pattern("^(a |an )?(time)( question| field)?$"), QuestionType.TIME);
        TYPE_NAMES.put(Text.pattern("^(a |an )?(linear scale|scale|rating)( question)?$"), QuestionType.LINEAR_SCALE);
    }

    record Plan(List<FormOperation> operations, String clarificationQuestion) {

        private static Plan of(FormOperation operation) {
            return new Plan(List.of(operation), null);
        }

        private static Plan clarify(String question) {
            return new Plan(List.of(), question);
        }
    }

    private interface Rule extends BiFunction<String, FormSchema, Plan> {
    }

    private static final List<Rule> RULES = List.of(
            OperationPlanner::changeTitle,
            OperationPlanner::changeDescription,
            OperationPlanner::addSection,
            OperationPlanner::removeSection,
            OperationPlanner::changeRequirement,
            OperationPlanner::removeQuestions,
            OperationPlanner::changeOptions,
            OperationPlanner::renameOrRetype,
            OperationPlanner::moveToEdge,
            OperationPlanner::moveNextTo,
            OperationPlanner::addQuestion);

    private OperationPlanner() {
    }

    static Plan plan(String instruction, FormSchema form) {
        List<Plan> plans = Arrays.stream(CLAUSE_SEPARATOR.split(instruction))
                .map(clause -> Text.trim(clause).replaceAll("[.!?]+$", ""))
                .filter(clause -> !clause.isEmpty())
                .map(clause -> planClause(clause, form))
                .filter(Objects::nonNull).toList();
        List<FormOperation> operations = plans.stream().flatMap(plan -> plan.operations().stream()).toList();
        if (!operations.isEmpty()) {
            return new Plan(operations, null);
        }
        return Plan.clarify(plans.stream().map(Plan::clarificationQuestion).filter(Objects::nonNull).findFirst()
                .orElse("Which part of the form should I change? Mention the question or section by name."));
    }

    private static Plan planClause(String clause, FormSchema form) {
        return RULES.stream().map(rule -> rule.apply(clause, form)).filter(Objects::nonNull).findFirst().orElse(null);
    }

    private static Plan changeTitle(String clause, FormSchema form) {
        Matcher match = firstMatch(clause, CHANGE_TITLE, NAME_FORM);
        if (match != null) {
            return Plan.of(new FormOperation.UpdateTitle(unquote(match.group(1))));
        }
        return Text.found(CHANGE_TITLE_WITHOUT_VALUE, clause) ? Plan.clarify("What should the new title be?") : null;
    }

    private static Plan changeDescription(String clause, FormSchema form) {
        Matcher match = Text.match(CHANGE_DESCRIPTION, clause);
        return match == null ? null : Plan.of(new FormOperation.UpdateDescription(unquote(match.group(1))));
    }

    private static Plan addSection(String clause, FormSchema form) {
        Matcher match = Text.match(ADD_SECTION, clause);
        if (match == null) {
            return null;
        }
        String title = unquote(match.group(1));
        return Plan.of(new FormOperation.AddSection(title.isEmpty() ? "New Section" : KeywordMatcher.titleCase(title), null, null));
    }

    private static Plan removeSection(String clause, FormSchema form) {
        Matcher match = Text.match(REMOVE_SECTION, clause);
        Section section = match == null ? null : findSection(match.group(1), form);
        return section == null ? null : Plan.of(new FormOperation.RemoveSection(section.id()));
    }

    private static Plan changeRequirement(String clause, FormSchema form) {
        Matcher match = firstMatch(clause, SET_REQUIREMENT, STATE_REQUIREMENT);
        if (match == null) {
            return null;
        }
        boolean required = !Text.found(OPTIONAL, match.group(2));
        List<Question> questions = Text.found(EVERY_QUESTION, match.group(1))
                ? form.questions().toList() : findQuestions(match.group(1), form);
        if (questions.isEmpty()) {
            return Plan.clarify(notFound(match.group(1)) + " Which question did you mean?");
        }
        return new Plan(questions.stream().map(question -> update(question,
                new QuestionChanges(null, null, null, required, null, null))).toList(), null);
    }

    private static Plan removeQuestions(String clause, FormSchema form) {
        Matcher match = Text.match(REMOVE_QUESTION, clause);
        if (match == null) {
            return null;
        }
        List<Question> questions = findQuestions(match.group(1), form);
        if (questions.isEmpty()) {
            return Plan.clarify(notFound(match.group(1)) + " Which question should I remove?");
        }
        return new Plan(questions.stream().<FormOperation>map(question -> new FormOperation.RemoveQuestion(question.id())).toList(), null);
    }

    private static Plan changeOptions(String clause, FormSchema form) {
        Matcher match = Text.match(SET_OPTIONS, clause);
        if (match == null) {
            return null;
        }
        Question question = findQuestion(match.group(1), form);
        List<String> options = Arrays.stream(OPTION_SEPARATOR.split(match.group(2))).map(OperationPlanner::unquote)
                .filter(option -> !option.isEmpty()).toList();
        if (question == null || options.isEmpty()) {
            return Plan.clarify("Which question should get these options?");
        }
        return Plan.of(update(question, new QuestionChanges(null, null, null, null, options, null)));
    }

    private static Plan renameOrRetype(String clause, FormSchema form) {
        Matcher match = Text.match(RENAME_OR_RETYPE, clause);
        Question question = match == null ? null : findQuestion(match.group(1), form);
        if (question == null) {
            return null;
        }
        String target = unquote(match.group(2));
        QuestionType type = TYPE_NAMES.entrySet().stream().filter(entry -> Text.found(entry.getKey(), target))
                .map(Map.Entry::getValue).findFirst().orElse(null);
        if (type == null) {
            return Plan.of(update(question, new QuestionChanges(null, KeywordMatcher.titleCase(target), null, null, null, null)));
        }
        List<String> options = type.isChoice() && question.options() == null
                ? QuestionPhraseParser.defaultOptions(question.title()) : null;
        return Plan.of(update(question, new QuestionChanges(type, null, null, null, options, null)));
    }

    private static Plan moveToEdge(String clause, FormSchema form) {
        Matcher match = Text.match(MOVE_TO_EDGE, clause);
        Question question = match == null ? null : findQuestion(match.group(1), form);
        if (question == null) {
            return null;
        }
        boolean toTop = Text.found(TOP, match.group(2));
        Section section = form.sections().get(toTop ? 0 : form.sections().size() - 1);
        long index = toTop ? 0 : section.questions().size();
        return Plan.of(new FormOperation.ReorderQuestion(question.id(), section.id(), index));
    }

    private static Plan moveNextTo(String clause, FormSchema form) {
        Matcher match = Text.match(MOVE_NEXT_TO, clause);
        Question question = match == null ? null : findQuestion(match.group(1), form);
        Question anchor = match == null ? null : findQuestion(match.group(3), form);
        if (question == null || anchor == null || question.id().equals(anchor.id())) {
            return null;
        }
        Section section = form.sections().stream().filter(candidate -> candidate.questions().contains(anchor)).findFirst().orElseThrow();
        List<String> others = section.questions().stream().map(Question::id).filter(id -> !id.equals(question.id())).toList();
        long index = others.indexOf(anchor.id()) + (Text.found(AFTER, match.group(2)) ? 1 : 0);
        return Plan.of(new FormOperation.ReorderQuestion(question.id(), section.id(), index));
    }

    private static Plan addQuestion(String clause, FormSchema form) {
        Matcher match = Text.match(ADD_QUESTION, clause);
        if (match == null) {
            return null;
        }
        String phrase = match.group(1);
        Matcher target = Text.match(TARGET_SECTION, phrase);
        Section section = target == null ? null : findSection(target.group(1), form);
        QuestionInput question = QuestionPhraseParser.parse(target == null ? phrase : phrase.substring(0, target.start()));
        if (question == null) {
            return Plan.clarify("What question would you like me to add?");
        }
        return Plan.of(new FormOperation.AddQuestion(question, section == null ? null : section.id(), null));
    }

    private static FormOperation update(Question question, QuestionChanges changes) {
        return new FormOperation.UpdateQuestion(question.id(), changes);
    }

    private static Matcher firstMatch(String clause, Pattern first, Pattern second) {
        Matcher match = Text.match(first, clause);
        return match == null ? Text.match(second, clause) : match;
    }

    private static Section findSection(String phrase, FormSchema form) {
        return KeywordMatcher.findBest(phrase, form.sections(), Section::title);
    }

    private static Question findQuestion(String phrase, FormSchema form) {
        return KeywordMatcher.findBest(phrase, form.questions().toList(), Question::title);
    }

    private static List<Question> findQuestions(String phrases, FormSchema form) {
        return Arrays.stream(TARGET_SEPARATOR.split(phrases)).map(phrase -> findQuestion(phrase, form))
                .filter(Objects::nonNull).distinct().toList();
    }

    private static String notFound(String phrase) {
        return "I couldn't find a question matching " + Text.quoted(unquote(phrase)) + ".";
    }

    private static String unquote(String text) {
        return Text.trim(QUOTES.matcher(Text.trim(text)).replaceAll(""));
    }
}

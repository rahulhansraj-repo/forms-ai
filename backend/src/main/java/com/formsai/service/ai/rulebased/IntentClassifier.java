package com.formsai.service.ai.rulebased;

import static com.formsai.util.Text.found;

import com.formsai.model.chat.ChatIntent;
import com.formsai.service.ai.AiContext;
import com.formsai.util.Text;
import java.util.regex.Pattern;

final class IntentClassifier {

    private static final Pattern PUBLISH = Text.pattern("\\b(publish|upload|push|export)\\b"
            + "|\\b(create|make|build|generate|put|turn|convert|send)\\s+(it|this|that|the (form|draft))\\s+(in|on|to|into|as)\\s+"
            + "(a\\s+)?(real\\s+)?(google forms?|g ?forms?)\\b"
            + "|\\b(create|make)\\s+(the\\s+)?(actual|real)\\s+(google\\s+)?form\\b"
            + "|\\b(create|make|generate|build)\\s+(the|my|this)\\s+(g-?form|google form)\\b"
            + "|^(please\\s+)?(create|make|generate|build)\\s+(g-?form|google form)[\\s.!]*$"
            + "|\\b(make|take)\\s+(it|this|the form)\\s+live\\b|\\bgo live\\b");
    private static final Pattern SUGGEST = Text.pattern("\\bwhat (else|other|more)\\b|\\bsuggest(ions?)?\\b"
            + "|\\b(ideas?|recommend\\w*)\\b.*\\bquestions?\\b"
            + "|\\b(give|show|get)\\s+me\\s+(some\\s+|more\\s+|other\\s+|different\\s+|new\\s+)?(questions|ideas|suggestions|ones)\\b"
            + "|\\b(different|other|more|new) (ones|suggestions)\\b"
            + "|\\bwhat (questions|should i ask|can i ask|could i ask)\\b");
    private static final Pattern ACCEPT = Text.pattern("\\b(add|use|include|take|keep|accept|go with|put in|insert)\\b");
    private static final Pattern ACCEPT_REFERENCE = Text.pattern("\\b(those|these|them|all|both|everything|suggestions?|suggested|ones"
            + "|first|second|third|fourth|fifth|last|\\d+)\\b");
    private static final Pattern REGENERATE = Text.pattern("\\b(regenerate|re-?generate|redo|start over|recreate|re-?create|rewrite|rebuild)\\b"
            + "|\\b(another|new|different|better|simpler|shorter|longer|cleaner) version\\b|\\b(fewer|less) questions\\b"
            + "|\\bmake (it|this|the form) (simpler|shorter|longer|better|more detailed)\\b");
    private static final Pattern CREATE = Text.pattern("\\b(create|build|generate|design|draft|set up|prepare|need|want|make)\\s+(me\\s+)?"
            + "(a|an|another|new)\\b.*\\b(g?forms?|survey|questionnaire|poll|quiz)\\b");
    private static final Pattern CREATE_VAGUELY = Text.pattern("\\b(create|make|build|generate|design|draft|set up|need|want|prepare|start)\\b.*"
            + "\\b(g?forms?|survey|questionnaire|registration|application|poll|quiz|sign[- ]?up|rsvp)\\b");
    private static final Pattern MODIFY = Text.pattern("\\b(add|remove|delete|drop|rename|change|update|edit|replace|move|reorder|swap|insert"
            + "|include|exclude|set|mark|turn|make)\\b|\\bget rid of\\b"
            + "|\\b(should|must|needs to) be\\s+(required|mandatory|optional)\\b");
    private static final Pattern INFORMATION =
            Text.pattern("^(what|how|why|who|when|where|explain|tell me|is|are|does|do|can you explain)\\b");

    private static final Pattern SHEET = Text.pattern("\\b(google\\s+sheets?|spreadsheets?|sheets?)\\b");
    private static final Pattern SHEET_OR_TAB = Text.pattern("\\b(google\\s+sheets?|spreadsheets?|sheets?\\d*|tabs?)\\b");
    private static final Pattern SPREADSHEET = Text.pattern("\\b(google\\s+sheets?|spreadsheets?)\\b");
    private static final Pattern SHEET_PART =
            Text.pattern("\\b(rows?|columns?|cells?|ranges?|[A-Z]{1,3}\\d+:[A-Z]{1,3}\\d+)\\b");
    private static final Pattern DATA = Text.pattern("\\bdata\\b");
    private static final Pattern FORM = Text.pattern("\\b(forms?|gforms?)\\b");
    private static final Pattern CREATE_SHEET = Text.pattern("\\b(create|make|build|set up|start|generate)\\b");
    private static final Pattern NEW_TAB = Text.pattern("\\b(add|another|new)\\s+(?:a\\s+)?(?:new\\s+)?(?:sheet|tab)\\b");
    private static final Pattern SWITCH_SHEET = Text.pattern("\\b(?:switch(?:\\s+over)?\\s+to|use|work\\s+(?:on|with)|connect|link|open)\\b.*"
            + "\\b(?:google\\s+sheets?|spreadsheets?|sheets?)\\b");
    private static final Pattern SWITCH_TARGET = Text.pattern("\\b(instead|existing|another|other|different|this|that|my)\\b");
    private static final Pattern READ_SHEET = Text.pattern("\\b(read|show|display|list|what|which|how many|tell me|see)\\b");
    private static final Pattern MODIFY_SHEET = Text.pattern("\\b(add|create|remove|delete|rename|change|update|edit|insert|clear|format|bold"
            + "|resize|set|write|put|fill|make|freeze)\\b");
    private static final Pattern SHOW_ME = Text.pattern("\\b(show|tell)\\s+me\\b");

    private IntentClassifier() {
    }

    static ChatIntent classify(String text, AiContext context) {
        String message = Text.trim(text);
        if (found(PUBLISH, message)) {
            return ChatIntent.CREATE_GOOGLE_FORM;
        }
        ChatIntent sheetIntent = sheetIntent(message, context);
        if (sheetIntent != null) {
            return sheetIntent;
        }
        if (acceptsSuggestions(message, context)) {
            return ChatIntent.ACCEPT_SUGGESTIONS;
        }
        if (found(SUGGEST, message)) {
            return ChatIntent.SUGGEST_QUESTIONS;
        }
        if (found(REGENERATE, message)) {
            return ChatIntent.REGENERATE_FORM;
        }
        if (found(CREATE, message)) {
            return ChatIntent.CREATE_FORM;
        }
        if (found(INFORMATION, message)) {
            return ChatIntent.NORMAL_CHAT;
        }
        if (found(MODIFY, message) && context.currentForm() != null) {
            return ChatIntent.MODIFY_FORM;
        }
        if (found(CREATE_VAGUELY, message)) {
            return ChatIntent.CREATE_FORM;
        }
        return found(MODIFY, message) ? ChatIntent.MODIFY_FORM : ChatIntent.NORMAL_CHAT;
    }

    private static ChatIntent sheetIntent(String message, AiContext context) {
        if (found(SWITCH_SHEET, message) && found(SWITCH_TARGET, message) && !found(SHEET_PART, message)
                && !found(CREATE_SHEET, message)) {
            return ChatIntent.LINK_SHEET;
        }
        boolean asksForTab = found(NEW_TAB, message) && !found(SPREADSHEET, message);
        if (found(SHEET, message) && found(CREATE_SHEET, message) && !found(FORM, message) && !asksForTab) {
            return ChatIntent.CREATE_SHEET;
        }
        if (context.currentSpreadsheet() == null || !concernsSheet(message, context.currentSpreadsheet())) {
            return null;
        }
        boolean modifies = found(MODIFY_SHEET, SHOW_ME.matcher(message).replaceFirst(""));
        if (found(READ_SHEET, message) && !modifies) {
            return ChatIntent.READ_SHEET;
        }
        return found(MODIFY_SHEET, message) ? ChatIntent.MODIFY_SHEET : null;
    }

    private static boolean concernsSheet(String message, AiContext.SpreadsheetSummary spreadsheet) {
        String lowered = Text.lower(message);
        return found(SHEET_OR_TAB, message) || found(SHEET_PART, message) || found(DATA, message)
                || spreadsheet.tabs().stream().anyMatch(tab -> lowered.contains(Text.lower(tab.title())));
    }

    private static boolean acceptsSuggestions(String message, AiContext context) {
        return !context.openSuggestions().isEmpty() && found(ACCEPT, message)
                && (found(ACCEPT_REFERENCE, message) || context.openSuggestions().stream()
                        .anyMatch(suggestion -> KeywordMatcher.mentions(message, suggestion.question().title())));
    }
}

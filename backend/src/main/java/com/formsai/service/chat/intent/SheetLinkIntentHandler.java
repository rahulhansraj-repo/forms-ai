package com.formsai.service.chat.intent;

import com.formsai.exception.SheetsException;
import com.formsai.model.chat.ChatIntent;
import com.formsai.model.sheet.SheetAction;
import com.formsai.model.sheet.Spreadsheet;
import com.formsai.model.sheet.SpreadsheetLink;
import com.formsai.repository.SpreadsheetRepository;
import com.formsai.service.sheet.SheetActionService;
import com.formsai.util.Text;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class SheetLinkIntentHandler implements IntentHandler {

    private final SheetActionService actions;
    private final SpreadsheetRepository spreadsheets;

    SheetLinkIntentHandler(SheetActionService actions, SpreadsheetRepository spreadsheets) {
        this.actions = actions;
        this.spreadsheets = spreadsheets;
    }

    @Override
    public Set<ChatIntent> intents() {
        return Set.of(ChatIntent.LINK_SHEET);
    }

    @Override
    public IntentOutcome handle(String message, IntentDecision decision, ChatContext context) {
        Optional<SpreadsheetLink> link = SpreadsheetLink.findIn(message);
        if (link.isPresent() && !link.get().usable()) {
            return IntentOutcome.clarify(link.get().problem());
        }
        String spreadsheetId = link.map(SpreadsheetLink::spreadsheetId)
                .or(() -> findByTitle(message, context.conversationId())).orElse(null);
        if (spreadsheetId == null) {
            return IntentOutcome.clarify(Clarifications.SPREADSHEET_LINK_NEEDED);
        }
        Spreadsheet active = context.sheets().spreadsheet();
        if (active != null && active.googleSpreadsheetId().equals(spreadsheetId)) {
            return IntentOutcome.reply(ChatIntent.LINK_SHEET, Text.quoted(active.title())
                    + " is already the active Google Sheet in this chat. Ask me to read or change it.");
        }
        try {
            SheetAction action = actions.prepareLink(context.sheets(), spreadsheetId);
            return IntentOutcome.sheetAction(ChatIntent.LINK_SHEET, describe(action.plannedTitle()), action.id());
        } catch (SheetsException error) {
            return IntentOutcome.clarify(error.getMessage());
        }
    }

    private Optional<String> findByTitle(String message, UUID conversationId) {
        String text = Text.lower(message);
        return spreadsheets.listByConversation(conversationId).stream()
                .filter(spreadsheet -> text.contains(Text.lower(spreadsheet.title())))
                .max(Comparator.comparingInt(spreadsheet -> spreadsheet.title().length()))
                .map(Spreadsheet::googleSpreadsheetId);
    }

    private static String describe(String title) {
        return title == null
                ? "I found a Google Sheets link. To open it, Forms AI needs your Google account with Google Sheets access."
                        + " Click Connect Google Sheet and follow the prompt."
                : "Google Sheet found: " + Text.quoted(title) + ". Click Connect Google Sheet to use it in this chat."
                        + " Connecting does not change anything in the spreadsheet.";
    }
}

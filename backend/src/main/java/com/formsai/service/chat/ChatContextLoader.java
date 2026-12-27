package com.formsai.service.chat;

import com.formsai.model.chat.Conversation;
import com.formsai.model.chat.Message;
import com.formsai.model.form.VersionedDraft;
import com.formsai.model.sheet.RecordMemory;
import com.formsai.model.sheet.SheetSession;
import com.formsai.model.sheet.Spreadsheet;
import com.formsai.model.suggestion.SuggestionSet;
import com.formsai.repository.ConversationRepository;
import com.formsai.repository.FormRepository;
import com.formsai.repository.RecordMemoryRepository;
import com.formsai.repository.SpreadsheetRepository;
import com.formsai.service.ai.AiContext;
import com.formsai.service.chat.intent.ChatContext;
import com.formsai.service.form.FormService;
import com.formsai.service.suggestion.SuggestionService;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class ChatContextLoader {

    private static final int MAX_TURNS = 12;
    private static final int MAX_TURN_LENGTH = 2000;

    private final ConversationRepository conversations;
    private final FormRepository formRepository;
    private final FormService forms;
    private final SuggestionService suggestions;
    private final SpreadsheetRepository spreadsheets;
    private final RecordMemoryRepository recordMemories;

    ChatContextLoader(ConversationRepository conversations, FormRepository formRepository, FormService forms,
                      SuggestionService suggestions, SpreadsheetRepository spreadsheets, RecordMemoryRepository recordMemories) {
        this.conversations = conversations;
        this.formRepository = formRepository;
        this.forms = forms;
        this.suggestions = suggestions;
        this.spreadsheets = spreadsheets;
        this.recordMemories = recordMemories;
    }

    ChatContext load(Conversation conversation) {
        UUID conversationId = conversation.id();
        VersionedDraft draft = formRepository.findLatestDraft(conversationId)
                .map(found -> new VersionedDraft(found, forms.currentVersion(found))).orElse(null);
        SuggestionSet openSuggestions = suggestions.findOpen(conversationId).orElse(null);
        Spreadsheet spreadsheet = spreadsheets.findActive(conversationId).orElse(null);
        RecordMemory memory = spreadsheet == null ? null
                : recordMemories.find(conversationId, spreadsheet.id()).orElse(null);
        AiContext ai = new AiContext(
                recentTurns(conversationId),
                draft == null ? null : draft.version().schema(),
                openSuggestions == null ? List.of() : openSuggestions.suggestions(),
                spreadsheet == null ? null : describe(spreadsheet),
                memory == null || memory.subject() == null ? null : describe(memory.subject()));
        return new ChatContext(conversation.userId(), conversationId, draft, openSuggestions,
                new SheetSession(conversation.userId(), conversationId, spreadsheet, memory), ai);
    }

    private List<AiContext.Turn> recentTurns(UUID conversationId) {
        List<AiContext.Turn> turns = new ArrayList<>(conversations.listMessages(conversationId, MAX_TURNS, null).stream()
                .map(message -> new AiContext.Turn(message.role() == Message.Role.USER,
                        Text.head(message.content(), MAX_TURN_LENGTH))).toList());
        Collections.reverse(turns);
        return turns;
    }

    private static AiContext.SpreadsheetSummary describe(Spreadsheet spreadsheet) {
        return new AiContext.SpreadsheetSummary(spreadsheet.title(), spreadsheet.origin(), spreadsheet.tabs().stream()
                .map(tab -> new AiContext.TabSummary(tab.title(), tab.rowCount(), tab.columnCount(), tab.headers())).toList());
    }

    private static AiContext.RecordSummary describe(RecordMemory.KnownRecord subject) {
        return new AiContext.RecordSummary(subject.label(), subject.tab(), subject.identifiers());
    }
}

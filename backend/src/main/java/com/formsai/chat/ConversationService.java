package com.formsai.chat;

import com.formsai.common.AppClock;
import com.formsai.common.KeysetCursor;
import com.formsai.common.Page;
import com.formsai.common.error.AppException;
import com.formsai.form.FormDraft;
import com.formsai.form.FormRepository;
import com.formsai.sheet.SheetActionView;
import com.formsai.sheet.SheetActionViews;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ConversationService {

    private final ConversationRepository conversations;
    private final FormRepository forms;
    private final SheetActionViews sheetActions;
    private final AppClock clock;

    ConversationService(ConversationRepository conversations, FormRepository forms, SheetActionViews sheetActions, AppClock clock) {
        this.conversations = conversations;
        this.forms = forms;
        this.sheetActions = sheetActions;
        this.clock = clock;
    }

    public ConversationView.Summary create(UUID userId, String title) {
        Conversation conversation = Conversation.start(userId, ConversationTitle.fromRequest(title), clock.now());
        conversations.insert(conversation);
        return ConversationView.Summary.of(conversation);
    }

    public Page<ConversationView.Summary> list(UUID userId, int limit, String cursor) {
        List<Conversation> rows = conversations.listByUser(userId, limit + 1, KeysetCursor.decode(cursor));
        return Page.fromOverfetch(rows, limit, last -> new KeysetCursor(last.updatedAt(), last.id()).encode())
                .map(ConversationView.Summary::of);
    }

    public ConversationView.Detail get(UUID userId, UUID conversationId) {
        Conversation conversation = requireOwned(conversationId, userId);
        UUID draftId = forms.findLatestDraft(conversationId).map(FormDraft::id).orElse(null);
        return new ConversationView.Detail(conversation.id(), conversation.title(), conversation.updatedAt(),
                conversation.createdAt(), draftId);
    }

    public void delete(UUID userId, UUID conversationId) {
        if (!conversations.deleteOwned(conversationId, userId)) {
            throw AppException.notFound("Conversation");
        }
    }

    public Page<MessageView> listMessages(UUID userId, UUID conversationId, int limit, String cursor) {
        requireOwned(conversationId, userId);
        List<Message> newestFirst = conversations.listMessages(conversationId, limit + 1, KeysetCursor.decode(cursor));
        Page<Message> page = Page.fromOverfetch(newestFirst, limit,
                oldest -> new KeysetCursor(oldest.createdAt(), oldest.id()).encode());
        List<Message> readingOrder = new ArrayList<>(page.items());
        Collections.reverse(readingOrder);
        return new Page<>(describe(readingOrder), page.nextCursor());
    }

    Conversation requireOwned(UUID conversationId, UUID userId) {
        return conversations.findById(conversationId).filter(conversation -> conversation.userId().equals(userId))
                .orElseThrow(() -> AppException.notFound("Conversation"));
    }

    List<MessageView> describe(List<Message> messages) {
        List<UUID> actionIds = messages.stream().map(Message::sheetActionId).filter(Objects::nonNull).toList();
        Map<UUID, SheetActionView> actions = actionIds.isEmpty() ? Map.of() : sheetActions.describeByIds(actionIds);
        return messages.stream().map(message -> MessageView.of(message,
                message.sheetActionId() == null ? null : actions.get(message.sheetActionId()))).toList();
    }
}

package com.formsai.chat;

import com.formsai.chat.intent.ChatContext;
import com.formsai.chat.intent.IntentOutcome;
import com.formsai.chat.intent.IntentRouter;
import com.formsai.common.AppClock;
import com.formsai.form.DraftView;
import com.formsai.form.DraftViews;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChatService {

    public record ChatTurn(ConversationView.Summary conversation, MessageView userMessage, MessageView assistantMessage,
                           DraftView draft, boolean draftChanged) {
    }

    private final ConversationService conversationService;
    private final ConversationRepository conversations;
    private final ChatContextLoader contextLoader;
    private final IntentRouter router;
    private final DraftViews draftViews;
    private final AppClock clock;

    ChatService(ConversationService conversationService, ConversationRepository conversations, ChatContextLoader contextLoader,
                IntentRouter router, DraftViews draftViews, AppClock clock) {
        this.conversationService = conversationService;
        this.conversations = conversations;
        this.contextLoader = contextLoader;
        this.router = router;
        this.draftViews = draftViews;
        this.clock = clock;
    }

    public ChatTurn sendMessage(UUID userId, UUID conversationId, String content) {
        Conversation conversation = conversationService.requireOwned(conversationId, userId);
        ChatContext context = contextLoader.load(conversation);
        Message question = Message.fromUser(conversationId, content, clock.now());
        conversations.insertMessage(question);

        IntentOutcome outcome = router.handle(content, context);

        conversations.updateMessageIntent(question.id(), outcome.intent());
        Message answer = toMessage(outcome, conversationId, clock.now());
        conversations.insertMessage(answer);
        Conversation updated = recordActivity(conversation, content);

        List<MessageView> messages = conversationService.describe(List.of(question.classify(outcome.intent()), answer));
        DraftView draft = outcome.changedDraft() == null ? null : draftViews.describe(outcome.changedDraft());
        return new ChatTurn(ConversationView.Summary.of(updated), messages.get(0), messages.get(1), draft, draft != null);
    }

    private static Message toMessage(IntentOutcome outcome, UUID conversationId, Instant at) {
        return outcome.isSheetResult()
                ? Message.notice(conversationId, outcome.reply(), null, outcome.sheetActionId(), at)
                : Message.fromAssistant(conversationId, outcome.reply(), outcome.intent(), outcome.sheetActionId(), at);
    }

    private Conversation recordActivity(Conversation conversation, String content) {
        Instant now = clock.now();
        Conversation updated = conversation.title().equals(ConversationTitle.DEFAULT)
                ? conversation.retitle(ConversationTitle.fromMessage(content), now) : conversation.touch(now);
        conversations.update(updated);
        return updated;
    }
}

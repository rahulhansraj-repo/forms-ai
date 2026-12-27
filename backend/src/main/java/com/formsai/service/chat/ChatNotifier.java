package com.formsai.service.chat;

import com.formsai.model.chat.Message;
import com.formsai.model.chat.Message.PublishedForm;
import com.formsai.repository.ConversationRepository;
import com.formsai.util.AppClock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ChatNotifier {

    private final ConversationRepository conversations;
    private final AppClock clock;

    ChatNotifier(ConversationRepository conversations, AppClock clock) {
        this.conversations = conversations;
        this.clock = clock;
    }

    public Message postPublication(UUID conversationId, String content, PublishedForm publishedForm) {
        return post(conversationId, content, publishedForm, null);
    }

    public Message postSheetResult(UUID conversationId, String content, UUID sheetActionId) {
        return post(conversationId, content, null, sheetActionId);
    }

    private Message post(UUID conversationId, String content, PublishedForm publishedForm, UUID sheetActionId) {
        Instant now = clock.now();
        Message message = Message.notice(conversationId, content, publishedForm, sheetActionId, now);
        conversations.insertMessage(message);
        conversations.findById(conversationId).ifPresent(conversation -> conversations.update(conversation.touch(now)));
        return message;
    }
}

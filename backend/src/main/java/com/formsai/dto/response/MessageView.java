package com.formsai.dto.response;

import com.formsai.model.chat.ChatIntent;
import com.formsai.model.chat.Message;
import java.time.Instant;
import java.util.UUID;

public record MessageView(UUID id, UUID conversationId, Message.Role role, String content, ChatIntent intent,
                          PublishedFormView publishedForm, SheetActionView sheetAction, Instant createdAt) {

    public record PublishedFormView(String title, int versionNumber, String responderUrl, String editUrl) {
    }

    public static MessageView of(Message message, SheetActionView sheetAction) {
        Message.PublishedForm form = message.publishedForm();
        return new MessageView(message.id(), message.conversationId(), message.role(), message.content(), message.intent(),
                form == null ? null : new PublishedFormView(form.title(), form.versionNumber(), form.responderUrl(), form.editUrl()),
                sheetAction, message.createdAt());
    }
}

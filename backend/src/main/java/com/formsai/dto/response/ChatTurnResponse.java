package com.formsai.dto.response;

public record ChatTurnResponse(ConversationView.Summary conversation, MessageView userMessage, MessageView assistantMessage,
                               DraftView draft, boolean draftChanged) {
}

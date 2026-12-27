package com.formsai.service.chat.intent;

import com.formsai.model.chat.ChatIntent;
import java.util.Set;

interface IntentHandler {

    Set<ChatIntent> intents();

    IntentOutcome handle(String message, IntentDecision decision, ChatContext context);
}

package com.formsai.chat.intent;

import com.formsai.chat.ChatIntent;
import java.util.Set;

interface IntentHandler {

    Set<ChatIntent> intents();

    IntentOutcome handle(String message, IntentDecision decision, ChatContext context);
}

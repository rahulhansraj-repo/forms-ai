package com.formsai.service.chat.intent;

import com.formsai.model.chat.ChatIntent;

record IntentDecision(ChatIntent intent, String clarification, boolean acceptAllSuggestions, boolean requestsConfirmation) {

    static IntentDecision of(ChatIntent intent) {
        return new IntentDecision(intent, null, false, false);
    }

    static IntentDecision clarify(String question) {
        return new IntentDecision(ChatIntent.CLARIFICATION_REQUIRED, question, false, false);
    }

    static IntentDecision confirmSuggestions(String question) {
        return new IntentDecision(ChatIntent.CLARIFICATION_REQUIRED, question, false, true);
    }

    static IntentDecision acceptAll() {
        return new IntentDecision(ChatIntent.ACCEPT_SUGGESTIONS, null, true, false);
    }
}

package com.formsai.service.chat.intent;

import com.formsai.exception.AiException;
import com.formsai.exception.ValidationException;
import com.formsai.model.chat.ChatIntent;
import com.formsai.service.suggestion.SuggestionService;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class IntentRouter {

    private static final Logger log = LoggerFactory.getLogger(IntentRouter.class);

    private final IntentDetector detector;
    private final SuggestionService suggestions;
    private final Map<ChatIntent, IntentHandler> handlers = new EnumMap<>(ChatIntent.class);

    IntentRouter(IntentDetector detector, SuggestionService suggestions, List<IntentHandler> handlers) {
        this.detector = detector;
        this.suggestions = suggestions;
        handlers.forEach(handler -> handler.intents().forEach(intent -> this.handlers.put(intent, handler)));
    }

    public IntentOutcome handle(String message, ChatContext context) {
        IntentDecision decision = null;
        IntentOutcome outcome;
        try {
            decision = detector.detect(message, context);
            outcome = handlers.get(decision.intent()).handle(message, decision, context);
        } catch (AiException error) {
            outcome = explain(error, decision);
        } catch (ValidationException error) {
            outcome = IntentOutcome.clarify(Clarifications.rejectedChange(error.getMessage()));
        }
        if (context.openSuggestions() != null && (decision == null || decision.intent() != ChatIntent.ACCEPT_SUGGESTIONS)) {
            suggestions.settleConfirmation(context.openSuggestions(), decision != null && decision.requestsConfirmation());
        }
        return outcome;
    }

    private static IntentOutcome explain(AiException error, IntentDecision decision) {
        Object intent = decision == null ? "not detected" : decision.intent();
        if (error.outputRejected()) {
            log.warn("Rejected the AI output (intent: {}): {} {}", intent, error.getMessage(), error.details());
            return IntentOutcome.clarify(Clarifications.UNSAFE_AI_OUTPUT);
        }
        log.error("The AI provider failed (intent: {})", intent, error);
        return IntentOutcome.reply(ChatIntent.NORMAL_CHAT, Clarifications.AI_UNAVAILABLE);
    }
}

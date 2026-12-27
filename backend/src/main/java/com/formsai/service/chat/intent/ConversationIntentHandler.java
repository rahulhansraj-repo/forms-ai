package com.formsai.service.chat.intent;

import com.formsai.exception.AiException;
import com.formsai.model.chat.ChatIntent;
import com.formsai.model.chat.Message;
import com.formsai.service.ai.AiProvider;
import com.formsai.util.Text;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
class ConversationIntentHandler implements IntentHandler {

    private static final String NOTHING_TO_PUBLISH = "There's no draft to publish yet. Describe the form you need, and once the draft"
            + " looks right you can publish it with the Create GForm button in the preview.";
    private static final String PUBLISH_IN_PREVIEW = "I can't create Google Forms from chat. Open Show Preview, review the draft, and"
            + " click Create GForm. That button is the only way a real Google Form gets created.";

    private final AiProvider ai;

    ConversationIntentHandler(AiProvider ai) {
        this.ai = ai;
    }

    @Override
    public Set<ChatIntent> intents() {
        return Set.of(ChatIntent.NORMAL_CHAT, ChatIntent.CLARIFICATION_REQUIRED, ChatIntent.CREATE_GOOGLE_FORM);
    }

    @Override
    public IntentOutcome handle(String message, IntentDecision decision, ChatContext context) {
        String reply = switch (decision.intent()) {
            case CLARIFICATION_REQUIRED -> decision.clarification();
            case CREATE_GOOGLE_FORM -> context.hasDraft() ? PUBLISH_IN_PREVIEW : NOTHING_TO_PUBLISH;
            default -> answer(message, context);
        };
        return IntentOutcome.reply(decision.intent(), reply);
    }

    private String answer(String message, ChatContext context) {
        String reply = Text.trim(ai.reply(message, context.ai()));
        if (reply.isEmpty()) {
            throw AiException.rejected("The AI returned an empty reply.", null);
        }
        return Text.head(reply, Message.MAX_LENGTH);
    }
}

package com.formsai.service.ai.rulebased;

import com.formsai.util.Text;
import java.util.List;
import java.util.regex.Pattern;

final class CannedReplies {

    private record CannedReply(Pattern pattern, String reply) {
    }

    private static final List<CannedReply> REPLIES = List.of(
            new CannedReply(Text.pattern("\\bgoogle forms?\\b"), """
                    Google Forms is a free tool from Google for building surveys, quizzes, registrations and feedback forms. \
                    It supports question types such as short answer, paragraph, multiple choice, checkboxes, dropdowns, linear \
                    scales, dates and times, and it collects responses automatically, with summaries and an optional link to \
                    Google Sheets.

                    In Forms AI you describe the form you need, refine the draft in chat or in the preview, and publish it to \
                    Google Forms with the Create GForm button when you are ready."""),
            new CannedReply(Text.pattern("^(hi|hello|hey|good (morning|afternoon|evening))\\b"),
                    "Hi! Describe the form you need, for example \"Create a feedback form for students\", and I will draft it for you."),
            new CannedReply(Text.pattern("\\b(thanks|thank you|thx|cheers)\\b"),
                    "You are welcome! Let me know if you want to change anything else in your form."),
            new CannedReply(Text.pattern("\\b(help|what can you do|how does this work|how do i)\\b"), """
                    I can draft a form from a description, suggest extra questions, and edit your draft: add, remove or rename \
                    questions, change question types and options, mark questions as required, or regenerate the whole form. \
                    Open Show Preview to edit it by hand, and use Create GForm in the preview to publish it to Google Forms."""));

    private CannedReplies() {
    }

    static String replyTo(String message, boolean hasDraft) {
        String text = Text.trim(message);
        return REPLIES.stream().filter(candidate -> Text.found(candidate.pattern(), text)).map(CannedReply::reply).findFirst()
                .orElse(hasDraft
                        ? "I can keep improving your draft. Ask me to add, remove or change questions, or to suggest more questions."
                        : "I can help you design a Google Form. Describe what you need, for example \"Create a college hackathon"
                                + " registration form\".");
    }
}

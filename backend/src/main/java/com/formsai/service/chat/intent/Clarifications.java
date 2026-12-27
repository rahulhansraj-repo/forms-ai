package com.formsai.service.chat.intent;

import com.formsai.util.Text;

final class Clarifications {

    static final String GENERAL = "I'm not sure what you'd like me to do. Could you tell me a bit more? For example, describe a form"
            + " to create, or a change to make to your draft.";
    static final String AFFIRMATION_WITH_DRAFT =
            "Happy to help. What would you like me to do with your draft? You can ask me to add, remove or change questions.";
    static final String AFFIRMATION_WITHOUT_DRAFT =
            "What would you like to create? Describe the form you need and I will draft it for you.";
    static final String NO_DRAFT = "There's no form draft in this chat yet. Describe the form you need and I'll create one first.";
    static final String NO_SPREADSHEET = "There's no Google Sheet in this chat yet. Paste the link to an existing Google Sheet to use"
            + " it here, or ask me to create one, for example: \"Create a Google Sheet for hackathon registrations with columns Name,"
            + " Email and College\".";
    static final String SPREADSHEET_LINK_NEEDED = "Which Google Sheet should I use? Paste its link (it looks like"
            + " https://docs.google.com/spreadsheets/d/…/edit) or its spreadsheet ID.";
    static final String NO_SUGGESTIONS = "I don't have any pending suggestions to add. Would you like me to suggest some questions?";
    static final String UNCLEAR_SELECTION = "Which of the suggested questions should I add? You can say \"add all of them\","
            + " \"add 1 and 3\", or name the questions.";
    static final String UNSAFE_AI_OUTPUT =
            "I couldn't apply that safely. Could you rephrase it? Mentioning the exact question names helps.";
    static final String AI_UNAVAILABLE = "I'm having trouble reaching the AI service right now. Please try again in a moment.";
    static final String FORM_CHANGE_UNCLEAR =
            "Which part of the form should I change? Mention the question or section by name.";

    private Clarifications() {
    }

    static String confirmSuggestions(int count) {
        return "Just to confirm: should I add all " + Text.plural(count, "suggested question")
                + " to your form? Reply \"yes\" to add all of them, or name the ones you want.";
    }

    static String rejectedChange(String reason) {
        return "I couldn't make that change: " + reason;
    }
}

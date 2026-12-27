package com.formsai.service.chat;

import com.formsai.util.Text;

final class ConversationTitle {

    static final String DEFAULT = "New chat";
    private static final int MAX_LENGTH = 60;

    private ConversationTitle() {
    }

    static String fromRequest(String title) {
        return shorten(title == null ? "" : title);
    }

    static String fromMessage(String content) {
        return shorten(content.lines().filter(line -> !Text.trim(line).isEmpty()).findFirst().orElse(""));
    }

    private static String shorten(String raw) {
        String title = Text.trim(raw.replaceAll("[\\s\\u00A0]+", " "));
        if (title.isEmpty()) {
            return DEFAULT;
        }
        if (title.length() <= MAX_LENGTH) {
            return title;
        }
        String cut = title.substring(0, MAX_LENGTH - 1);
        int lastSpace = cut.lastIndexOf(' ');
        return (lastSpace > MAX_LENGTH / 2 ? cut.substring(0, lastSpace) : cut).stripTrailing() + "…";
    }
}

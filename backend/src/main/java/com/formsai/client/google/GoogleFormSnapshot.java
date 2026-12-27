package com.formsai.client.google;

import java.util.List;

public record GoogleFormSnapshot(String title, String description, String responderUrl, String editUrl, List<Item> items) {

    public enum ItemKind { QUESTION, PAGE_BREAK, TEXT, OTHER }

    public record Item(ItemKind kind, String title, String description, Question question) {
    }

    public record Question(String kind, boolean required, List<String> options, Scale scale) {
    }

    record Scale(int low, int high, String lowLabel, String highLabel) {
    }
}

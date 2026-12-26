package com.formsai.publishing;

import java.util.List;

record GoogleFormSnapshot(String title, String description, String responderUrl, String editUrl, List<Item> items) {

    enum ItemKind { QUESTION, PAGE_BREAK, TEXT, OTHER }

    record Item(ItemKind kind, String title, String description, Question question) {
    }

    record Question(String kind, boolean required, List<String> options, Scale scale) {
    }

    record Scale(int low, int high, String lowLabel, String highLabel) {
    }
}

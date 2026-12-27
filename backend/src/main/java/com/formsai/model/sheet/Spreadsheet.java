package com.formsai.model.sheet;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Spreadsheet(UUID id, UUID userId, UUID conversationId, String googleSpreadsheetId, String url, String title,
                          List<Tab> tabs, Origin origin, Instant activatedAt, Instant createdAt, Instant updatedAt) {

    public enum Origin { CREATED_BY_FORMS_AI, LINKED_EXISTING }

    public record Tab(int sheetId, String title, int rowCount, int columnCount, List<String> headers) {

        public Tab {
            headers = headers == null ? List.of() : headers;
        }

        public Tab withHeaders(List<String> newHeaders) {
            return new Tab(sheetId, title, rowCount, columnCount, newHeaders);
        }

        public static Tab find(List<Tab> tabs, String title) {
            return tabs.stream().filter(tab -> tab.title().equals(title)).findFirst()
                    .or(() -> tabs.stream().filter(tab -> tab.title().equalsIgnoreCase(title)).findFirst())
                    .orElse(null);
        }

        public static Tab findOrFirst(List<Tab> tabs, String title) {
            return title == null ? (tabs.isEmpty() ? null : tabs.get(0)) : find(tabs, title);
        }
    }

    public static Spreadsheet open(UUID userId, UUID conversationId, String googleSpreadsheetId, String url, String title,
                                   List<Tab> tabs, Origin origin, Instant at) {
        return new Spreadsheet(UUID.randomUUID(), userId, conversationId, googleSpreadsheetId, url, title, tabs, origin,
                at, at, at);
    }

    public Spreadsheet synchronize(String newTitle, String newUrl, List<Tab> newTabs, Instant at) {
        return new Spreadsheet(id, userId, conversationId, googleSpreadsheetId, newUrl, newTitle, newTabs, origin,
                activatedAt, createdAt, at);
    }

    public Spreadsheet activate(Instant at) {
        return new Spreadsheet(id, userId, conversationId, googleSpreadsheetId, url, title, tabs, origin, at, createdAt, at);
    }

    public List<String> allHeaders() {
        return tabs.stream().flatMap(tab -> tab.headers().stream()).filter(header -> !header.isBlank()).distinct().toList();
    }

    public List<String> tabTitles() {
        return tabs.stream().map(Tab::title).toList();
    }
}

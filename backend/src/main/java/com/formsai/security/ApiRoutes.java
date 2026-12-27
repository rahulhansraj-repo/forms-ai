package com.formsai.security;

import java.util.List;

public final class ApiRoutes {

    private static final List<String> PREFIXES =
            List.of("/auth", "/conversations", "/drafts", "/integrations", "/google-forms", "/sheets");

    private ApiRoutes() {
    }

    public static boolean contains(String path) {
        return PREFIXES.stream().anyMatch(prefix -> path.equals(prefix) || path.startsWith(prefix + "/"));
    }

    public static List<String> patterns() {
        return PREFIXES.stream().map(prefix -> prefix + "/**").toList();
    }
}

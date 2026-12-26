package com.formsai.common;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Text {

    private static final String SPACE = "\\s\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF";
    private static final Pattern EDGE_SPACE = Pattern.compile("^[" + SPACE + "]+|[" + SPACE + "]+\\z");

    private Text() {
    }

    public static Pattern pattern(String regex) {
        return Pattern.compile(adapt(regex), Pattern.CASE_INSENSITIVE);
    }

    public static Pattern exactPattern(String regex) {
        return Pattern.compile(adapt(regex));
    }

    private static String adapt(String regex) {
        StringBuilder adapted = new StringBuilder();
        boolean insideClass = false;
        for (int index = 0; index < regex.length(); index++) {
            char current = regex.charAt(index);
            if (current == '\\' && index + 1 < regex.length()) {
                char escaped = regex.charAt(++index);
                if (escaped == 's') {
                    adapted.append(insideClass ? SPACE : "[" + SPACE + "]");
                } else if (escaped == 'S') {
                    adapted.append("[^").append(SPACE).append(']');
                } else {
                    adapted.append(current).append(escaped);
                }
                continue;
            }
            if (current == '[') {
                insideClass = true;
            } else if (current == ']') {
                insideClass = false;
            }
            adapted.append(current == '$' && !insideClass ? "\\z" : String.valueOf(current));
        }
        return adapted.toString();
    }

    public static String trim(String value) {
        return EDGE_SPACE.matcher(value).replaceAll("");
    }

    public static String lower(String value) {
        return value.toLowerCase(Locale.ROOT);
    }

    public static String upper(String value) {
        return value.toUpperCase(Locale.ROOT);
    }

    public static String head(String value, int length) {
        return value.length() <= length ? value : value.substring(0, length);
    }

    public static String capitalize(String value) {
        return value.isEmpty() ? value : upper(value.substring(0, 1)) + value.substring(1);
    }

    public static String quoted(String value) {
        return "“" + value + "”";
    }

    public static boolean found(Pattern pattern, String value) {
        return pattern.matcher(value).find();
    }

    public static Matcher match(Pattern pattern, String value) {
        Matcher matcher = pattern.matcher(value);
        return matcher.find() ? matcher : null;
    }

    public static String plural(int count, String singular) {
        return plural(count, singular, singular + "s");
    }

    public static String plural(int count, String singular, String plural) {
        return count + " " + (count == 1 ? singular : plural);
    }

    public static String joinNaturally(List<String> parts) {
        if (parts.size() <= 1) {
            return String.join("", parts);
        }
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }
}

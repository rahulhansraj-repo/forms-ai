package com.formsai.service.sheet.record;

import static com.formsai.model.sheet.SheetGrid.cell;
import static com.formsai.util.Text.quoted;

import com.formsai.model.sheet.SheetGrid;
import com.formsai.service.sheet.record.RecordLocator.Ambiguous;
import com.formsai.service.sheet.record.RecordLocator.Found;
import com.formsai.service.sheet.record.RecordLocator.Lookup;
import com.formsai.util.Text;
import com.formsai.util.Words;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

record RecordWording(String tab, SheetGrid grid, String display) {

    private static final Pattern LETTERS = Pattern.compile("\\p{L}+");
    private static final Pattern PLURAL_ENDING = Pattern.compile("(?<=\\p{L}{3})s$");
    private static final Set<String> NOT_A_NOUN =
            Words.setOf("id name number no code email mail full first last roll e register registration reg");

    String unknownColumn(String column) {
        List<String> known = grid.headers().stream().filter(header -> !header.isEmpty()).toList();
        return "There is no " + quoted(column) + " column in " + quoted(tab) + "."
                + (known.isEmpty() ? "" : " The columns are " + String.join(", ", known) + ".");
    }

    String ambiguous(Ambiguous matches) {
        int column = matches.column();
        String noun = noun(column);
        String plural = noun.matches(".*[^aeiou]y") ? noun.substring(0, noun.length() - 1) + "ies" : noun + "s";
        String identifier = RecordLocator.identifierHeader(grid.headers(), column);
        return "I found " + matches.count() + " " + plural + " "
                + (isName(column) ? "named " + display : "with " + grid.headers().get(column) + " " + display)
                + ". Please provide the " + (identifier == null ? "" : identifier + " or ") + "row number.";
    }

    String notFound(Lookup lookup, Integer column) {
        if (lookup.row() != null) {
            return "Row " + lookup.row() + " in the " + quoted(tab) + " sheet is empty or doesn't exist. Please check the row number.";
        }
        if (column == null) {
            return "I couldn't find " + quoted(display) + " in the " + quoted(tab) + " sheet. Please provide the ID or row number.";
        }
        String missing = "I couldn't find a " + noun(column);
        if (isName(column)) {
            String identifier = Objects.requireNonNullElse(RecordLocator.identifierHeader(grid.headers(), column), "ID");
            return missing + " named " + display + " in the " + quoted(tab) + " sheet. Please provide " + display + "'s "
                    + identifier + " or row number.";
        }
        String header = grid.headers().get(column);
        return missing + " with " + header + " " + display + " in the " + quoted(tab) + " sheet. Please check the "
                + header + " or give the row number.";
    }

    String belongsToSomeoneElse(Found found, String label, String expectedLabel) {
        return "In " + quoted(tab) + ", " + lookupText(found) + " belongs to " + label + ", not " + expectedLabel
                + ". Please check it and try again.";
    }

    String identity(Found found, String label) {
        if (isName(found.column())) {
            Integer column = RecordLocator.identityColumn(grid, found.cells(), found.column());
            return column == null ? null
                    : label + " is " + grid.headers().get(column) + " " + cell(found.cells(), column) + ".";
        }
        return label.equalsIgnoreCase(display) ? null : Text.capitalize(lookupText(found)) + " is " + label + ".";
    }

    String partialMatch(Found found) {
        return found.exact() ? null : "I matched " + quoted(display) + " to " + quoted(found.matchedValue()) + ".";
    }

    static String sentences(String... parts) {
        return String.join(" ", Stream.of(parts).filter(part -> part != null && !part.isEmpty()).toList());
    }

    private String lookupText(Found found) {
        return found.column() == null ? display : grid.headers().get(found.column()) + " " + found.matchedValue();
    }

    private boolean isName(Integer column) {
        return RecordLocator.isNameColumn(grid.headers(), column);
    }

    private String noun(Integer column) {
        String fromHeader = Stream.of(grid.headers().get(column),
                        Objects.requireNonNullElse(RecordLocator.identifierHeader(grid.headers(), null), ""))
                .flatMap(header -> Words.of(header).stream())
                .filter(word -> !NOT_A_NOUN.contains(word) && LETTERS.matcher(word).matches()).findFirst().orElse(null);
        if (fromHeader != null) {
            return fromHeader;
        }
        String title = Words.comparable(tab);
        return LETTERS.matcher(title).matches() && !title.equals("sheet")
                ? PLURAL_ENDING.matcher(title).replaceFirst("") : "record";
    }
}

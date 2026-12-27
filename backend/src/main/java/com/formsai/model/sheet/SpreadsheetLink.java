package com.formsai.model.sheet;

import com.formsai.util.Text;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record SpreadsheetLink(String spreadsheetId, String problem) {

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{20,128}");
    private static final Pattern URL = Text.pattern("https?://[^\\s<>\"'`]+");
    private static final Pattern TRAILING_PUNCTUATION = Text.pattern("[.,;:!?)\\]}»”’]+$");
    private static final Pattern EXPLICIT_ID =
            Text.pattern("\\b(?:spreadsheet|sheet)\\s*id\\b\\s*(?:is|:|=|-)?\\s*[\"'“‘`]?([^\\s\"'”’`,;]+)");
    private static final String HINT = "Open the spreadsheet in Google Sheets and copy the link from the address bar. "
            + "It looks like https://docs.google.com/spreadsheets/d/…/edit.";

    public static Optional<SpreadsheetLink> findIn(String message) {
        List<SpreadsheetLink> links = new ArrayList<>();
        Matcher urls = URL.matcher(message);
        while (urls.find()) {
            fromUrl(withoutTrailingPunctuation(urls.group())).ifPresent(links::add);
        }
        List<SpreadsheetLink> usable = links.stream().filter(SpreadsheetLink::usable).distinct().toList();
        if (usable.size() > 1) {
            return invalid("That message contains more than one Google Sheets link. Send one link at a time.");
        }
        return usable.stream().findFirst().or(() -> links.stream().findFirst()).or(() -> fromExplicitId(message));
    }

    public static boolean isValidId(String value) {
        return ID.matcher(value).matches();
    }

    public static String canonicalUrl(String spreadsheetId) {
        return "https://docs.google.com/spreadsheets/d/" + spreadsheetId + "/edit";
    }

    public boolean usable() {
        return spreadsheetId != null;
    }

    private static Optional<SpreadsheetLink> fromExplicitId(String message) {
        Matcher match = Text.match(EXPLICIT_ID, message);
        if (match == null) {
            return Optional.empty();
        }
        String candidate = withoutTrailingPunctuation(match.group(1));
        return isValidId(candidate)
                ? Optional.of(new SpreadsheetLink(candidate, null))
                : invalid(Text.quoted(Text.head(candidate, 60)) + " is not a valid Google Sheets spreadsheet ID. " + HINT);
    }

    private static Optional<SpreadsheetLink> fromUrl(String candidate) {
        URI url;
        try {
            url = new URI(candidate);
        } catch (URISyntaxException notALink) {
            return Optional.empty();
        }
        String host = url.getHost() == null ? "" : Text.lower(url.getHost());
        if (!host.equals("docs.google.com") && !host.equals("drive.google.com")) {
            return Optional.empty();
        }
        List<String> segments = Arrays.stream(url.getRawPath().split("/")).filter(segment -> !segment.isEmpty()).toList();
        if (host.equals("drive.google.com") || segments.isEmpty() || !segments.get(0).equals("spreadsheets")) {
            return invalid("That link is not a Google Sheet. " + HINT);
        }
        int marker = segments.indexOf("d");
        String id = marker > 0 && marker + 1 < segments.size() ? segments.get(marker + 1) : "";
        if (id.equals("e")) {
            return invalid("That is a “Publish to the web” link, which cannot be edited. " + HINT);
        }
        return isValidId(id)
                ? Optional.of(new SpreadsheetLink(id, null))
                : invalid("That Google Sheets link does not contain a valid spreadsheet ID. " + HINT);
    }

    private static Optional<SpreadsheetLink> invalid(String problem) {
        return Optional.of(new SpreadsheetLink(null, problem));
    }

    private static String withoutTrailingPunctuation(String value) {
        return TRAILING_PUNCTUATION.matcher(value).replaceFirst("");
    }
}

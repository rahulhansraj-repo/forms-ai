package com.formsai.client.google;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.client.HttpJsonClient;
import com.formsai.client.HttpJsonClient.Response;
import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import com.formsai.exception.GoogleAuthException;
import com.formsai.exception.SheetsException;
import com.formsai.model.sheet.SheetStep.InputMode;
import com.formsai.model.sheet.Spreadsheet.Tab;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class GoogleSheetsClient {

    private static final Logger log = LoggerFactory.getLogger(GoogleSheetsClient.class);
    private static final String SHEETS_API = "https://sheets.googleapis.com/v4/spreadsheets";
    private static final String FIELDS = "?fields=" + HttpJsonClient.encodeComponent("spreadsheetId,spreadsheetUrl,"
            + "properties.title,sheets.properties(sheetId,title,sheetType,gridProperties(rowCount,columnCount))");
    private static final Pattern MISSING_SCOPE = Pattern.compile("insufficient.*scope", Pattern.CASE_INSENSITIVE);
    private static final int MAX_GOOGLE_MESSAGE = 200;

    public record Snapshot(String spreadsheetId, String title, String url, List<Tab> tabs) {
    }

    private final HttpJsonClient http;

    GoogleSheetsClient(HttpJsonClient http) {
        this.http = http;
    }

    public Snapshot createSpreadsheet(String accessToken, String title, List<String> tabTitles) {
        List<?> sheets = tabTitles.stream().map(tab -> Map.of("properties", Map.of("title", tab))).toList();
        Map<String, Object> body = Map.of("properties", Map.of("title", title), "sheets", sheets);
        return snapshot(call("create the spreadsheet", () -> http.sendJson("POST", SHEETS_API + FIELDS, accessToken, body)));
    }

    public Snapshot getSpreadsheet(String accessToken, String spreadsheetId) {
        return snapshot(call("read the spreadsheet", () -> http.get(url(spreadsheetId) + FIELDS, accessToken)));
    }

    public List<List<String>> readValues(String accessToken, String spreadsheetId, String range) {
        return rows(call("read the range", () -> http.get(valuesUrl(spreadsheetId, range), accessToken)));
    }

    public List<List<List<String>>> readRanges(String accessToken, String spreadsheetId, List<String> ranges) {
        if (ranges.isEmpty()) {
            return List.of();
        }
        String query = ranges.stream().map(range -> "ranges=" + HttpJsonClient.encodeComponent(range))
                .collect(Collectors.joining("&"));
        JsonNode body = call("read the ranges", () -> http.get(url(spreadsheetId) + "/values:batchGet?" + query, accessToken));
        List<List<List<String>>> result = new ArrayList<>();
        body.path("valueRanges").forEach(valueRange -> result.add(rows(valueRange)));
        return result;
    }

    public void writeValues(String accessToken, String spreadsheetId, String range, List<List<String>> values, InputMode mode) {
        Map<String, Object> body = Map.of("range", range, "majorDimension", "ROWS", "values", values);
        call("write the values", () -> http.sendJson("PUT",
                valuesUrl(spreadsheetId, range) + "?valueInputOption=" + mode, accessToken, body));
    }

    public void appendValues(String accessToken, String spreadsheetId, String range, List<List<String>> values) {
        Map<String, Object> body = Map.of("majorDimension", "ROWS", "values", values);
        call("append the rows", () -> http.sendJson("POST",
                valuesUrl(spreadsheetId, range) + ":append?valueInputOption=RAW&insertDataOption=INSERT_ROWS", accessToken, body));
    }

    public void clearValues(String accessToken, String spreadsheetId, String range) {
        call("clear the range", () -> http.sendJson("POST", valuesUrl(spreadsheetId, range) + ":clear", accessToken, Map.of()));
    }

    public void batchUpdate(String accessToken, String spreadsheetId, List<Map<String, Object>> requests) {
        if (!requests.isEmpty()) {
            call("update the spreadsheet", () -> http.sendJson("POST", url(spreadsheetId) + ":batchUpdate", accessToken,
                    Map.of("requests", requests)));
        }
    }

    private static String url(String spreadsheetId) {
        return SHEETS_API + "/" + HttpJsonClient.encodeComponent(spreadsheetId);
    }

    private static String valuesUrl(String spreadsheetId, String range) {
        return url(spreadsheetId) + "/values/" + HttpJsonClient.encodeComponent(range);
    }

    private static Snapshot snapshot(JsonNode body) {
        String id = body.path("spreadsheetId").asText();
        String url = body.path("spreadsheetUrl").asText();
        JsonNode title = body.path("properties").path("title");
        if (id.isEmpty() || url.isEmpty() || !title.isTextual()) {
            throw new SheetsException("Google Sheets returned an unexpected response.");
        }
        List<Tab> tabs = new ArrayList<>();
        body.path("sheets").forEach(sheet -> {
            JsonNode properties = sheet.path("properties");
            if (properties.path("sheetType").asText("GRID").equals("GRID")) {
                JsonNode grid = properties.path("gridProperties");
                tabs.add(new Tab(properties.path("sheetId").asInt(), properties.path("title").asText(),
                        grid.path("rowCount").asInt(), grid.path("columnCount").asInt(), List.of()));
            }
        });
        return new Snapshot(id, title.textValue(), url, tabs);
    }

    private static List<List<String>> rows(JsonNode valueRange) {
        List<List<String>> rows = new ArrayList<>();
        valueRange.path("values").forEach(row -> {
            List<String> cells = new ArrayList<>();
            row.forEach(cell -> cells.add(cell.asText()));
            rows.add(cells);
        });
        return rows;
    }

    private JsonNode call(String operation, Supplier<Response> request) {
        Response response;
        try {
            response = request.get();
        } catch (AppException error) {
            throw new SheetsException("Google Sheets could not be reached. Check your connection and try again.", 0, error);
        }
        if (response.successful()) {
            return response.body();
        }
        throw failure(response, operation);
    }

    private AppException failure(Response response, String operation) {
        JsonNode error = response.body().path("error");
        String message = error.path("message").asText();
        int status = response.status();
        log.warn("Google Sheets could not {}: status {}, reason {}", operation, status, error.path("status").asText("unknown"));
        if (status == 401) {
            return new GoogleAuthException(ErrorCode.GOOGLE_RECONNECT_REQUIRED,
                    "Your Google connection has expired. Please reconnect Google.");
        }
        if (status == 403 && MISSING_SCOPE.matcher(message).find()) {
            return new GoogleAuthException(ErrorCode.GOOGLE_SHEETS_ACCESS_REQUIRED,
                    "Allow Forms AI to use Google Sheets, then try again.");
        }
        return new SheetsException(switch (status) {
            case 400 -> "Google Sheets could not " + operation
                    + (message.isEmpty() ? "." : ": " + Text.head(message, MAX_GOOGLE_MESSAGE));
            case 403 -> "Your Google account does not have permission to change this spreadsheet.";
            case 404 -> "This spreadsheet no longer exists or your Google account can no longer open it.";
            case 429 -> "Google Sheets is receiving too many requests. Please wait a minute and try again.";
            default -> "Google Sheets could not " + operation + ". Please try again.";
        }, status, null);
    }
}

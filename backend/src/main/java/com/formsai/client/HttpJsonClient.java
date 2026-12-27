package com.formsai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import com.formsai.util.Json;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class HttpJsonClient {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(20);

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(DEFAULT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public record Response(int status, JsonNode body) {

        public boolean successful() {
            return status >= 200 && status < 300;
        }
    }

    public Response get(String url, String bearerToken) {
        return send(request(url, bearerToken, DEFAULT_TIMEOUT).GET().build());
    }

    public Response sendJson(String method, String url, String bearerToken, Object body, Duration timeout) {
        return send(request(url, bearerToken, timeout)
                .header("Content-Type", "application/json")
                .method(method, BodyPublishers.ofString(Json.write(body)))
                .build());
    }

    public Response sendJson(String method, String url, String bearerToken, Object body) {
        return sendJson(method, url, bearerToken, body, DEFAULT_TIMEOUT);
    }

    public Response postForm(String url, Map<String, String> values) {
        return send(HttpRequest.newBuilder(URI.create(url))
                .timeout(DEFAULT_TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(BodyPublishers.ofString(formEncoded(values)))
                .build());
    }

    public static String formEncoded(Map<String, String> values) {
        return values.entrySet().stream()
                .map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                .collect(Collectors.joining("&"));
    }

    public static String encodeComponent(String value) {
        return encode(value).replace("+", "%20");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private HttpRequest.Builder request(String url, String bearerToken, Duration timeout) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(timeout).header("Authorization", "Bearer " + bearerToken);
    }

    private Response send(HttpRequest request) {
        try {
            HttpResponse<String> response = http.send(request, BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Response(response.statusCode(), parse(response.body()));
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw unreachable(error);
        } catch (IOException error) {
            throw unreachable(error);
        }
    }

    private JsonNode parse(String body) {
        if (body.isEmpty()) {
            return NullNode.instance;
        }
        try {
            return Json.read(body);
        } catch (IllegalArgumentException notJson) {
            return TextNode.valueOf(body);
        }
    }

    private AppException unreachable(Exception cause) {
        return new AppException(ErrorCode.EXTERNAL_SERVICE_FAILED, "An external service could not be reached.", null, cause);
    }
}

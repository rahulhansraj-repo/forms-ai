package com.formsai.client.google;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.formsai.client.HttpJsonClient;
import com.formsai.client.HttpJsonClient.Response;
import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import com.formsai.exception.GoogleAuthException;
import com.formsai.model.form.FormSchema;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class GoogleFormsClient {

    private static final Logger log = LoggerFactory.getLogger(GoogleFormsClient.class);
    private static final String FORMS_API = "https://forms.googleapis.com/v1/forms";

    private final HttpJsonClient http;

    GoogleFormsClient(HttpJsonClient http) {
        this.http = http;
    }

    public String createForm(String accessToken, String title) {
        Map<String, Object> body = Map.of("info", Map.of("title", title, "documentTitle", title));
        Response response = requireSuccess(http.sendJson("POST", FORMS_API, accessToken, body), "create form");
        String formId = response.body().path("formId").asText();
        if (formId.isEmpty()) {
            throw failed("Google Forms returned an unexpected response while creating the form.");
        }
        return formId;
    }

    public void replaceItems(String accessToken, String formId, FormSchema form) {
        int existingItems = fetchForm(accessToken, formId).path("items").size();
        List<Object> requests = new ArrayList<>();
        for (int index = 0; index < existingItems; index++) {
            requests.add(Map.of("deleteItem", Map.of("location", Map.of("index", 0))));
        }
        List<ObjectNode> items = GoogleFormMapper.toItems(form);
        for (int index = 0; index < items.size(); index++) {
            requests.add(Map.of("createItem", Map.of("item", items.get(index), "location", Map.of("index", index))));
        }
        if (!requests.isEmpty()) {
            batchUpdate(accessToken, formId, requests, "add items");
        }
    }

    public void applySettings(String accessToken, String formId, FormSchema form) {
        Map<String, Object> update = Map.of(
                "info", Map.of("title", form.title(), "description", form.description()),
                "updateMask", "title,description");
        batchUpdate(accessToken, formId, List.of(Map.of("updateFormInfo", update)), "apply settings");
    }

    public GoogleFormSnapshot readForm(String accessToken, String formId) {
        JsonNode form = fetchForm(accessToken, formId);
        String documentUrl = "https://docs.google.com/forms/d/" + HttpJsonClient.encodeComponent(formId);
        List<GoogleFormSnapshot.Item> items = new ArrayList<>();
        form.path("items").forEach(item -> items.add(GoogleFormMapper.toSnapshotItem(item)));
        return new GoogleFormSnapshot(
                Text.trim(form.path("info").path("title").asText()),
                Text.trim(form.path("info").path("description").asText()),
                form.path("responderUri").asText(documentUrl + "/viewform"),
                documentUrl + "/edit",
                items);
    }

    private JsonNode fetchForm(String accessToken, String formId) {
        Response response = requireSuccess(http.get(formUrl(formId), accessToken), "read form");
        if (response.body().path("formId").asText().isEmpty()) {
            throw failed("Google Forms returned an unexpected form document.");
        }
        return response.body();
    }

    private void batchUpdate(String accessToken, String formId, List<?> requests, String operation) {
        requireSuccess(http.sendJson("POST", formUrl(formId) + ":batchUpdate", accessToken, Map.of("requests", requests)), operation);
    }

    private String formUrl(String formId) {
        return FORMS_API + "/" + HttpJsonClient.encodeComponent(formId);
    }

    private Response requireSuccess(Response response, String operation) {
        if (response.successful()) {
            return response;
        }
        log.warn("Google Forms could not {}: status {}", operation, response.status());
        if (response.status() == 401 || response.status() == 403) {
            throw new GoogleAuthException(ErrorCode.GOOGLE_RECONNECT_REQUIRED,
                    "Google Forms access was denied. Please reconnect Google Forms and try again.");
        }
        throw failed("Google Forms could not " + operation + ". Please try again.");
    }

    private AppException failed(String message) {
        return new AppException(ErrorCode.GOOGLE_FORMS_FAILED, message);
    }
}

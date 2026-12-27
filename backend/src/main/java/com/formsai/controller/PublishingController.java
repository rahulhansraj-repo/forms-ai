package com.formsai.controller;

import com.formsai.dto.request.PublishRequest;
import com.formsai.dto.response.PublishResponse;
import com.formsai.security.CurrentUser;
import com.formsai.security.RateLimited;
import com.formsai.security.RateLimited.Policy;
import com.formsai.service.publishing.PublishingService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PublishingController {

    private final PublishingService publishing;

    public PublishingController(PublishingService publishing) {
        this.publishing = publishing;
    }

    @PostMapping("/google-forms/publish")
    @RateLimited(Policy.PUBLISHING)
    public PublishResponse publish(CurrentUser user, @Valid @RequestBody PublishRequest request) {
        return publishing.publish(user.id(), request.draftId(), request.versionId());
    }
}

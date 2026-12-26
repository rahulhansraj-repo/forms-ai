package com.formsai.publishing;

import com.formsai.auth.CurrentUser;
import com.formsai.config.RateLimited;
import com.formsai.config.RateLimited.Policy;
import com.formsai.publishing.PublishingService.PublishResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PublishingController {

    public record PublishRequest(@NotNull UUID draftId, @NotNull UUID versionId) {
    }

    private final PublishingService publishing;

    public PublishingController(PublishingService publishing) {
        this.publishing = publishing;
    }

    @PostMapping("/google-forms/publish")
    @RateLimited(Policy.PUBLISHING)
    public PublishResult publish(CurrentUser user, @Valid @RequestBody PublishRequest request) {
        return publishing.publish(user.id(), request.draftId(), request.versionId());
    }
}

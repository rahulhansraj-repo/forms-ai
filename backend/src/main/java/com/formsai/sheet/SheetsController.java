package com.formsai.sheet;

import com.formsai.auth.CurrentUser;
import com.formsai.config.RateLimited;
import com.formsai.config.RateLimited.Policy;
import com.formsai.sheet.SheetActionService.ExecutionResult;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SheetsController {

    public record ExecuteRequest(Boolean confirmDestructive) {
    }

    private final SheetActionService actions;

    SheetsController(SheetActionService actions) {
        this.actions = actions;
    }

    @PostMapping("/sheets/actions/{actionId}/execute")
    @RateLimited(Policy.SHEETS)
    public ExecutionResult execute(CurrentUser user, @PathVariable UUID actionId,
                                   @RequestBody(required = false) ExecuteRequest request) {
        boolean confirmed = request != null && Boolean.TRUE.equals(request.confirmDestructive());
        return actions.execute(user.id(), actionId, confirmed);
    }
}

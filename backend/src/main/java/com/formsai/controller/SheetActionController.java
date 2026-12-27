package com.formsai.controller;

import com.formsai.dto.request.ExecuteSheetActionRequest;
import com.formsai.dto.response.SheetActionResponse;
import com.formsai.security.CurrentUser;
import com.formsai.security.RateLimited;
import com.formsai.security.RateLimited.Policy;
import com.formsai.service.sheet.SheetActionService;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SheetActionController {

    private final SheetActionService actions;

    SheetActionController(SheetActionService actions) {
        this.actions = actions;
    }

    @PostMapping("/sheets/actions/{actionId}/execute")
    @RateLimited(Policy.SHEETS)
    public SheetActionResponse execute(CurrentUser user, @PathVariable UUID actionId,
                                       @RequestBody(required = false) ExecuteSheetActionRequest request) {
        boolean confirmed = request != null && Boolean.TRUE.equals(request.confirmDestructive());
        return actions.execute(user.id(), actionId, confirmed);
    }
}

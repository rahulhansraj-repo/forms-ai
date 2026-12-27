package com.formsai.dto.request;

import com.formsai.model.chat.Message;
import com.formsai.util.Text;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(
        @NotNull @Size(min = 1, message = "Message cannot be empty.") @Size(max = Message.MAX_LENGTH) String content) {

    public SendMessageRequest {
        content = content == null ? null : Text.trim(content);
    }
}

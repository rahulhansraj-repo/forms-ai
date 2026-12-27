package com.formsai.controller;

import com.formsai.dto.request.CreateConversationRequest;
import com.formsai.dto.request.SendMessageRequest;
import com.formsai.dto.response.ChatTurnResponse;
import com.formsai.dto.response.ConversationResponse;
import com.formsai.dto.response.ConversationView;
import com.formsai.dto.response.MessageView;
import com.formsai.pagination.Page;
import com.formsai.pagination.PageLimit;
import com.formsai.security.CurrentUser;
import com.formsai.security.RateLimited;
import com.formsai.security.RateLimited.Policy;
import com.formsai.service.chat.ChatService;
import com.formsai.service.chat.ConversationService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/conversations")
public class ConversationController {

    private final ConversationService conversations;
    private final ChatService chat;

    public ConversationController(ConversationService conversations, ChatService chat) {
        this.conversations = conversations;
        this.chat = chat;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationResponse<ConversationView.Summary> create(
            CurrentUser user, @Valid @RequestBody(required = false) CreateConversationRequest request) {
        return new ConversationResponse<>(conversations.create(user.id(), request == null ? null : request.title()));
    }

    @GetMapping
    public Page<ConversationView.Summary> list(CurrentUser user, @RequestParam(defaultValue = "30") int limit,
                                               @RequestParam(required = false) String cursor) {
        return conversations.list(user.id(), PageLimit.require(limit), cursor);
    }

    @GetMapping("/{conversationId}")
    public ConversationResponse<ConversationView.Detail> get(CurrentUser user, @PathVariable UUID conversationId) {
        return new ConversationResponse<>(conversations.get(user.id(), conversationId));
    }

    @DeleteMapping("/{conversationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(CurrentUser user, @PathVariable UUID conversationId) {
        conversations.delete(user.id(), conversationId);
    }

    @GetMapping("/{conversationId}/messages")
    public Page<MessageView> listMessages(CurrentUser user, @PathVariable UUID conversationId,
                                          @RequestParam(defaultValue = "50") int limit,
                                          @RequestParam(required = false) String cursor) {
        return conversations.listMessages(user.id(), conversationId, PageLimit.require(limit), cursor);
    }

    @PostMapping("/{conversationId}/messages")
    @RateLimited(Policy.CHAT)
    public ChatTurnResponse sendMessage(CurrentUser user, @PathVariable UUID conversationId,
                                        @Valid @RequestBody SendMessageRequest request) {
        return chat.sendMessage(user.id(), conversationId, request.content());
    }
}

package com.orderpilot.ai.api;

import com.orderpilot.ai.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ChatResponse chat(@RequestHeader("Authorization") String authorizationHeader,
                             @Valid @RequestBody ChatRequest request) {
        return new ChatResponse(chatService.chat(request.message(), request.history(), authorizationHeader));
    }
}
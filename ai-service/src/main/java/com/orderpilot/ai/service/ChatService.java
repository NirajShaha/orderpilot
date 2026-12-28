package com.orderpilot.ai.service;

import com.orderpilot.ai.tools.CatalogTools;
import com.orderpilot.ai.tools.InventoryTools;
import com.orderpilot.ai.tools.OrderTools;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final ChatClient chatClient;

    public ChatService(ChatClient.Builder builder,
                       CatalogTools catalogTools,
                       InventoryTools inventoryTools,
                       OrderTools orderTools) {
        this.chatClient = builder
                .defaultSystem("You are OrderPilot's helpful assistant. Use the provided tools to answer questions about products, stock levels, and the signed-in customer's orders. Never invent prices, stock numbers, or order details; if data is missing, say so. Keep answers concise.")
                .defaultTools(catalogTools, inventoryTools, orderTools)
                .build();
    }

    public String chat(String message, String authorizationHeader) {
        try {
            String reply = chatClient.prompt()
                    .user(message)
                    .toolContext(Map.of("authorization", authorizationHeader))
                    .call()
                    .content();
            return reply == null ? "No answer from the assistant." : reply;
        } catch (Exception ex) {
            log.error("AI chat failed: {}", ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI assistant is temporarily unavailable");
        }
    }
}
package com.orderpilot.ai.service;

import com.orderpilot.ai.api.ChatTurn;
import com.orderpilot.ai.tools.CatalogTools;
import com.orderpilot.ai.tools.InventoryTools;
import com.orderpilot.ai.tools.OrderTools;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
public class ChatService {

    static final int MAX_HISTORY_TURNS = 10;

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final ChatClient chatClient;

    public ChatService(ChatClient.Builder builder,
                       CatalogTools catalogTools,
                       InventoryTools inventoryTools,
                       OrderTools orderTools) {
        this.chatClient = builder
                .defaultSystem("You are OrderPilot's helpful assistant. Use the provided tools to answer questions about products, stock levels, and the signed-in customer's orders. Use the conversation history to understand follow-up questions, but always fetch live data with tools before stating prices, stock numbers, or order details. Never invent data; if something is missing, say so. Keep answers concise and use short markdown lists where helpful.")
                .defaultTools(catalogTools, inventoryTools, orderTools)
                .build();
    }

    public String chat(String message, List<ChatTurn> history, String authorizationHeader) {
        String userPrompt = buildUserPrompt(message, history);
        try {
            String reply = chatClient.prompt()
                    .user(userPrompt)
                    .toolContext(Map.of("authorization", authorizationHeader))
                    .call()
                    .content();
            return reply == null ? "No answer from the assistant." : reply;
        } catch (Exception ex) {
            log.error("AI chat failed: {}", ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI assistant is temporarily unavailable");
        }
    }

    static String buildUserPrompt(String message, List<ChatTurn> history) {
        if (history == null || history.isEmpty()) {
            return message;
        }
        List<ChatTurn> recent = history.size() > MAX_HISTORY_TURNS
                ? history.subList(history.size() - MAX_HISTORY_TURNS, history.size())
                : history;

        StringBuilder prompt = new StringBuilder("Conversation so far (oldest first):\n");
        int included = 0;
        for (ChatTurn turn : recent) {
            if (turn == null || turn.role() == null || turn.content() == null || turn.content().isBlank()) {
                continue;
            }
            String speaker = "user".equals(turn.role()) ? "User" : "Assistant";
            prompt.append(speaker).append(": ").append(turn.content().trim()).append('\n');
            included++;
        }
        if (included == 0) {
            return message;
        }
        prompt.append("\nCurrent user message: ").append(message);
        return prompt.toString();
    }
}

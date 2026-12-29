package com.orderpilot.ai.service;

import com.orderpilot.ai.api.ChatTurn;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatServiceTest {

    @Test
    void promptWithoutHistoryIsJustTheMessage() {
        assertEquals("Hello", ChatService.buildUserPrompt("Hello", null));
        assertEquals("Hello", ChatService.buildUserPrompt("Hello", List.of()));
    }

    @Test
    void promptIncludesPriorTurnsInOrder() {
        String prompt = ChatService.buildUserPrompt("What about its stock?", List.of(
                new ChatTurn("user", "Show me products"),
                new ChatTurn("assistant", "We have Mouse and Keyboard.")
        ));

        assertTrue(prompt.startsWith("Conversation so far (oldest first):\n"));
        assertTrue(prompt.contains("User: Show me products\nAssistant: We have Mouse and Keyboard.\n"));
        assertTrue(prompt.endsWith("Current user message: What about its stock?"));
    }

    @Test
    void promptKeepsOnlyTheMostRecentTenTurns() {
        List<ChatTurn> history = new ArrayList<>(IntStream.rangeClosed(1, 12)
                .mapToObj(i -> new ChatTurn(i % 2 == 0 ? "assistant" : "user", "turn-" + i))
                .toList());

        String prompt = ChatService.buildUserPrompt("Now", history);

        assertFalse(prompt.contains("turn-1\n"));
        assertFalse(prompt.contains("turn-2\n"));
        assertTrue(prompt.contains("turn-3\n"));
        assertTrue(prompt.contains("turn-12\n"));
        assertEquals(10, prompt.split("\n").length - 3);
    }

    @Test
    void promptIgnoresBlankTurnsAndFallsBackWhenNothingUsable() {
        assertEquals("Hi", ChatService.buildUserPrompt("Hi", List.of(
                new ChatTurn("user", "   "),
                new ChatTurn("assistant", "")
        )));
    }
}

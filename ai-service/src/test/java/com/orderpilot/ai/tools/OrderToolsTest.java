package com.orderpilot.ai.tools;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OrderToolsTest {

    private MockRestServiceServer server;
    private OrderTools tools;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        tools = new OrderTools(builder);
    }

    @Test
    void listMyOrdersRequiresAuthorizationContext() {
        assertEquals("Not authenticated.", tools.listMyOrders(new ToolContext(Map.of())));
    }

    @Test
    void listMyOrdersForwardsAuthorizationHeaderAndReturnsBody() {
        server.expect(requestTo("http://order-service/orders"))
                .andExpect(header("Authorization", "Bearer token-123"))
                .andRespond(withSuccess("[{\"id\":\"order-1\",\"status\":\"CONFIRMED\"}]", MediaType.APPLICATION_JSON));

        String result = tools.listMyOrders(new ToolContext(Map.of("authorization", "Bearer token-123")));

        assertEquals("[{\"id\":\"order-1\",\"status\":\"CONFIRMED\"}]", result);
        server.verify();
    }

    @Test
    void listMyOrdersHandlesEmptyList() {
        server.expect(requestTo("http://order-service/orders"))
                .andExpect(header("Authorization", "Bearer token-123"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertEquals("You have no orders.",
                tools.listMyOrders(new ToolContext(Map.of("authorization", "Bearer token-123"))));
        server.verify();
    }

    @Test
    void listMyOrdersReportsClientErrors() {
        server.expect(requestTo("http://order-service/orders"))
                .andExpect(header("Authorization", "Bearer expired"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertEquals("Could not load your orders (HTTP 401).",
                tools.listMyOrders(new ToolContext(Map.of("authorization", "Bearer expired"))));
        server.verify();
    }

    @Test
    void listMyOrdersReportsServiceUnavailable() {
        server.expect(requestTo("http://order-service/orders"))
                .andExpect(header("Authorization", "Bearer token-123"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertEquals("Order service is unavailable.",
                tools.listMyOrders(new ToolContext(Map.of("authorization", "Bearer token-123"))));
        server.verify();
    }

    @Test
    void listMyOrdersTruncatesVeryLargeResponses() {
        String longBody = "y".repeat(7000);
        server.expect(requestTo("http://order-service/orders"))
                .andExpect(header("Authorization", "Bearer token-123"))
                .andRespond(withSuccess(longBody, MediaType.APPLICATION_JSON));

        String result = tools.listMyOrders(new ToolContext(Map.of("authorization", "Bearer token-123")));

        assertEquals(6003, result.length());
        assertTrue(result.endsWith("..."));
        server.verify();
    }
}

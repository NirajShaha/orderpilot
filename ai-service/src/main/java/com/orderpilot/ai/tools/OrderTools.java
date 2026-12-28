package com.orderpilot.ai.tools;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class OrderTools {

    private final RestClient restClient;

    public OrderTools(@LoadBalanced RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://order-service").build();
    }

    @Tool(name = "list_my_orders", description = "List the signed-in customer's own orders with id, status, total amount, currency and items.")
    public String listMyOrders(ToolContext toolContext) {
        Object authorization = toolContext.getContext().get("authorization");
        if (authorization == null) {
            return "Not authenticated.";
        }
        try {
            String body = restClient.get()
                    .uri("/orders")
                    .header("Authorization", authorization.toString())
                    .retrieve()
                    .body(String.class);
            if (body == null || body.equals("[]")) {
                return "You have no orders.";
            }
            return truncate(body, 6000);
        } catch (HttpClientErrorException ex) {
            return "Could not load your orders (HTTP " + ex.getStatusCode().value() + ").";
        } catch (RestClientException ex) {
            return "Order service is unavailable.";
        }
    }

    private String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + "...";
    }
}
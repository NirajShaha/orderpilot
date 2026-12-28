package com.orderpilot.ai.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class InventoryTools {

    private final RestClient restClient;

    public InventoryTools(@LoadBalanced RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://inventory-service").build();
    }

    @Tool(name = "get_product_stock", description = "Get the available and reserved stock quantities for a product id.")
    public String getProductStock(@ToolParam(description = "Numeric product id") Long productId) {
        try {
            String body = restClient.get().uri("/stock/{productId}", productId).retrieve().body(String.class);
            return body == null ? "Stock information not found." : body;
        } catch (RestClientException ex) {
            return "Inventory service is unavailable.";
        }
    }
}
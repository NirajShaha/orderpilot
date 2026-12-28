package com.orderpilot.ai.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class CatalogTools {

    private final RestClient restClient;

    public CatalogTools(@LoadBalanced RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://catalog-service").build();
    }

    @Tool(name = "list_products", description = "List the active products in the OrderPilot catalog with id, name, price and currency.")
    public String listProducts() {
        try {
            String body = restClient.get().uri("/products").retrieve().body(String.class);
            if (body == null || body.equals("[]")) {
                return "No products found.";
            }
            return truncate(body, 4000);
        } catch (RestClientException ex) {
            return "Catalog service is unavailable.";
        }
    }

    @Tool(name = "get_product", description = "Get details of one product by its numeric product id.")
    public String getProduct(@ToolParam(description = "Numeric product id") Long productId) {
        try {
            String body = restClient.get().uri("/products/{id}", productId).retrieve().body(String.class);
            return body == null ? "Product not found." : body;
        } catch (HttpClientErrorException.NotFound ex) {
            return "Product " + productId + " was not found.";
        } catch (RestClientException ex) {
            return "Catalog service is unavailable.";
        }
    }

    private String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + "...";
    }
}
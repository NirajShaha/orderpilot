package com.orderpilot.order.client;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class CatalogClient {

    private final RestClient restClient;

    public CatalogClient(@LoadBalanced RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://catalog-service").build();
    }

    public CatalogProduct getProduct(Long productId) {
        try {
            CatalogProduct product = restClient.get()
                    .uri("/products/{id}", productId)
                    .retrieve()
                    .body(CatalogProduct.class);
            if (product == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Empty response from catalog-service");
            }
            return product;
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product not found: " + productId);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catalog service unavailable");
        }
    }

    public record CatalogProduct(
            Long id,
            String name,
            String description,
            BigDecimal price,
            String currency,
            String imageKey,
            boolean active,
            Instant createdAt,
            Instant updatedAt
    ) {
    }
}
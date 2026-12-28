package com.orderpilot.catalog.product;

public record ProductImageUrlResponse(
        String url,
        long expiresInSeconds
) {
}
package com.orderpilot.catalog.product;

public record ImageUploadUrlResponse(
        String uploadUrl,
        String objectKey,
        long expiresInSeconds
) {
}
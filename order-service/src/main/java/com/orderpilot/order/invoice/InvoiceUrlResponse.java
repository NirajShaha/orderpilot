package com.orderpilot.order.invoice;

public record InvoiceUrlResponse(
        String url,
        long expiresInSeconds,
        String objectKey
) {
}
package com.orderpilot.catalog.product;

import jakarta.validation.constraints.NotBlank;

public record ImageUploadUrlRequest(
        @NotBlank String contentType
) {
}
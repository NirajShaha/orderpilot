package com.orderpilot.catalog.product;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SetProductImageRequest(
        @NotBlank @Size(max = 255) String imageKey
) {
}
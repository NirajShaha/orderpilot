package com.orderpilot.auth.api;

import java.time.Instant;

public record TokenResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt,
        UserResponse user
) {
}
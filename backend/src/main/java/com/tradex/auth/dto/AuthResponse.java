package com.tradex.auth.dto;

import java.util.UUID;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        long expiresInMs,
        UserSummaryDto user
) {
    public record UserSummaryDto(
            UUID id,
            String email,
            String username,
            String fullName,
            String role
    ) {}
}

package com.flagforge.identity.dto;

import java.util.UUID;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        UUID userId,
        String email,
        String fullName,
        UUID organizationId,
        String organizationName,
        String role
) {
    public static AuthResponse of(
            String token,
            long expiresInMs,
            UUID userId,
            String email,
            String fullName,
            UUID organizationId,
            String organizationName,
            String role
    ) {
        return new AuthResponse(
                token,
                "Bearer",
                expiresInMs,
                userId,
                email,
                fullName,
                organizationId,
                organizationName,
                role
        );
    }
}

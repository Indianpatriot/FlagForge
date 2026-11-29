package com.flagforge.identity.dto;

import java.util.UUID;

public record CurrentUserResponse(
        UUID id,
        String email,
        String fullName,
        UUID organizationId,
        String organizationName,
        String role
) {
}

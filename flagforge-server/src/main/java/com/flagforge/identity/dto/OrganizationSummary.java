package com.flagforge.identity.dto;

import java.util.UUID;

public record OrganizationSummary(
        UUID id,
        String name,
        String slug,
        String role
) {
}

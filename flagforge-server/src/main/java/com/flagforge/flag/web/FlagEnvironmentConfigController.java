package com.flagforge.flag.web;

import com.flagforge.flag.dto.FlagEnvironmentConfigResponse;
import com.flagforge.flag.dto.UpdateFlagConfigRequest;
import com.flagforge.flag.service.FlagService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/flags/{flagKey}/environments/{envKey}")
public class FlagEnvironmentConfigController {

    private final FlagService flagService;

    public FlagEnvironmentConfigController(FlagService flagService) {
        this.flagService = flagService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'EDITOR', 'VIEWER')")
    public ResponseEntity<FlagEnvironmentConfigResponse> getEnvironmentConfig(
            @PathVariable UUID projectId,
            @PathVariable String flagKey,
            @PathVariable String envKey
    ) {
        FlagEnvironmentConfigResponse response = flagService.getEnvironmentConfig(projectId, flagKey, envKey);
        String etag = "\"" + response.version() + "\"";
        return ResponseEntity.ok()
                .eTag(etag)
                .body(response);
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'EDITOR')")
    public ResponseEntity<FlagEnvironmentConfigResponse> updateEnvironmentConfig(
            @PathVariable UUID projectId,
            @PathVariable String flagKey,
            @PathVariable String envKey,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatchHeader,
            @Valid @RequestBody UpdateFlagConfigRequest request
    ) {
        Long expectedVersion = null;
        if (ifMatchHeader != null) {
            String cleanVersion = ifMatchHeader.replace("\"", "").replace("W/", "").trim();
            try {
                expectedVersion = Long.parseLong(cleanVersion);
            } catch (NumberFormatException ignored) {
            }
        }

        FlagEnvironmentConfigResponse response = flagService.updateEnvironmentConfig(
                projectId, flagKey, envKey, request, expectedVersion
        );
        String etag = "\"" + response.version() + "\"";
        return ResponseEntity.ok()
                .eTag(etag)
                .body(response);
    }
}

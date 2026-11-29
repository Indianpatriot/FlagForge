package com.flagforge.project.web;

import com.flagforge.project.dto.CreateEnvironmentRequest;
import com.flagforge.project.dto.EnvironmentResponse;
import com.flagforge.project.service.EnvironmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/environments")
public class EnvironmentController {

    private final EnvironmentService environmentService;

    public EnvironmentController(EnvironmentService environmentService) {
        this.environmentService = environmentService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'EDITOR', 'VIEWER')")
    public ResponseEntity<List<EnvironmentResponse>> listEnvironments(@PathVariable UUID projectId) {
        return ResponseEntity.ok(environmentService.listEnvironments(projectId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EnvironmentResponse> createEnvironment(
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateEnvironmentRequest request
    ) {
        EnvironmentResponse response = environmentService.createEnvironment(projectId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{envId}/api-key/rotate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EnvironmentResponse> rotateApiKey(
            @PathVariable UUID projectId,
            @PathVariable UUID envId
    ) {
        EnvironmentResponse response = environmentService.rotateApiKey(projectId, envId);
        return ResponseEntity.ok(response);
    }
}

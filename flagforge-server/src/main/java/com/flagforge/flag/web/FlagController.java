package com.flagforge.flag.web;

import com.flagforge.common.dto.PageResponse;
import com.flagforge.flag.dto.CreateFlagRequest;
import com.flagforge.flag.dto.FlagResponse;
import com.flagforge.flag.dto.UpdateFlagRequest;
import com.flagforge.flag.service.FlagService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/flags")
public class FlagController {

    private final FlagService flagService;

    public FlagController(FlagService flagService) {
        this.flagService = flagService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'EDITOR')")
    public ResponseEntity<FlagResponse> createFlag(
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateFlagRequest request
    ) {
        FlagResponse response = flagService.createFlag(projectId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'EDITOR', 'VIEWER')")
    public ResponseEntity<PageResponse<FlagResponse>> listFlags(
            @PathVariable UUID projectId,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable
    ) {
        return ResponseEntity.ok(flagService.listFlags(projectId, search, pageable));
    }

    @GetMapping("/{flagId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'EDITOR', 'VIEWER')")
    public ResponseEntity<FlagResponse> getFlag(
            @PathVariable UUID projectId,
            @PathVariable UUID flagId
    ) {
        return ResponseEntity.ok(flagService.getFlag(projectId, flagId));
    }

    @PutMapping("/{flagId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'EDITOR')")
    public ResponseEntity<FlagResponse> updateFlag(
            @PathVariable UUID projectId,
            @PathVariable UUID flagId,
            @Valid @RequestBody UpdateFlagRequest request
    ) {
        return ResponseEntity.ok(flagService.updateFlag(projectId, flagId, request));
    }

    @DeleteMapping("/{flagId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteFlag(
            @PathVariable UUID projectId,
            @PathVariable UUID flagId
    ) {
        flagService.deleteFlag(projectId, flagId);
        return ResponseEntity.noContent().build();
    }
}

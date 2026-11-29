package com.flagforge.identity.web;

import com.flagforge.identity.dto.CurrentUserResponse;
import com.flagforge.identity.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/me")
public class CurrentUserController {

    private final AuthService authService;

    public CurrentUserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<CurrentUserResponse> getCurrentUser(@AuthenticationPrincipal String userIdStr) {
        UUID userId = UUID.fromString(userIdStr);
        CurrentUserResponse response = authService.getCurrentUser(userId);
        return ResponseEntity.ok(response);
    }
}

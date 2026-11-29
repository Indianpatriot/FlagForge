package com.flagforge.common.security;

import com.flagforge.common.tenant.TenantContext;
import com.flagforge.project.domain.Environment;
import com.flagforge.project.repository.EnvironmentRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Component
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    private final EnvironmentRepository environmentRepository;

    public ApiKeyAuthenticationFilter(EnvironmentRepository environmentRepository) {
        this.environmentRepository = environmentRepository;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (!path.startsWith("/api/v1/sdk/")) {
            filterChain.doFilter(request, response);
            return;
        }

        String apiKeyHeader = request.getHeader("X-Environment-Key");
        if (apiKeyHeader == null || apiKeyHeader.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        String keyHash = ApiKeyGenerator.sha256(apiKeyHeader.trim());
        Optional<Environment> envOpt = environmentRepository.findByApiKeyHash(keyHash);

        if (envOpt.isPresent()) {
            Environment env = envOpt.get();
            TenantContext.setCurrentTenant(env.getOrganizationId());

            request.setAttribute("FLAGFORGE_ENV_ID", env.getId());
            request.setAttribute("FLAGFORGE_PROJECT_ID", env.getProjectId());
            request.setAttribute("FLAGFORGE_ORG_ID", env.getOrganizationId());

            var auth = new UsernamePasswordAuthenticationToken(
                    env.getId().toString(),
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_SDK_CLIENT"))
            );
            SecurityContextHolder.getContext().setAuthentication(auth);
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}

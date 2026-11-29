package com.flagforge.identity.service;

import com.flagforge.common.error.AppException;
import com.flagforge.common.error.OrganizationSelectionRequiredException;
import com.flagforge.common.error.ResourceConflictException;
import com.flagforge.common.security.JwtService;
import com.flagforge.common.tenant.TenantContext;
import com.flagforge.common.util.SlugUtils;
import com.flagforge.identity.domain.Membership;
import com.flagforge.identity.domain.MembershipRole;
import com.flagforge.identity.domain.Organization;
import com.flagforge.identity.domain.User;
import com.flagforge.identity.dto.AuthResponse;
import com.flagforge.identity.dto.CurrentUserResponse;
import com.flagforge.identity.dto.LoginRequest;
import com.flagforge.identity.dto.OrganizationSummary;
import com.flagforge.identity.dto.SignupRequest;
import com.flagforge.identity.repository.MembershipRepository;
import com.flagforge.identity.repository.OrganizationRepository;
import com.flagforge.identity.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            OrganizationRepository organizationRepository,
            MembershipRepository membershipRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        String normalizedEmail = request.email().toLowerCase().trim();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ResourceConflictException("An account with this email already exists");
        }

        // Generate unique slug from organization name
        String baseSlug = SlugUtils.toSlug(request.organizationName());
        String uniqueSlug = baseSlug;
        int counter = 1;
        while (organizationRepository.existsBySlug(uniqueSlug)) {
            uniqueSlug = baseSlug + "-" + counter++;
        }

        Organization org = new Organization(request.organizationName().trim(), uniqueSlug);
        organizationRepository.save(org);

        String encodedPassword = passwordEncoder.encode(request.password());
        User user = new User(normalizedEmail, encodedPassword, request.fullName().trim());
        userRepository.save(user);

        Membership membership = new Membership(org, user, MembershipRole.ADMIN);
        membershipRepository.save(membership);

        String token = jwtService.generateToken(user.getId(), user.getEmail(), org.getId(), membership.getRole().name());

        return AuthResponse.of(
                token,
                jwtService.getExpirationMs(),
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                org.getId(),
                org.getName(),
                membership.getRole().name()
        );
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        // Generic error message for both non-existent user and invalid password
        final String badCredentialsMessage = "Invalid email or password";

        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new BadCredentialsException(badCredentialsMessage));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException(badCredentialsMessage);
        }

        List<Membership> memberships = membershipRepository.findAllByUserIdWithOrganization(user.getId());
        if (memberships.isEmpty()) {
            throw new AppException("User has no organization memberships", HttpStatus.FORBIDDEN);
        }

        Membership activeMembership;
        if (request.organizationId() != null) {
            // User explicitly requested an organization
            activeMembership = memberships.stream()
                    .filter(m -> m.getOrganization().getId().equals(request.organizationId()))
                    .findFirst()
                    .orElseThrow(() -> new AppException("User does not belong to the specified organization", HttpStatus.FORBIDDEN));
        } else if (memberships.size() == 1) {
            // Unambiguous single membership
            activeMembership = memberships.get(0);
        } else {
            // Multiple memberships found without an organizationId passed
            List<OrganizationSummary> summaries = memberships.stream()
                    .map(m -> new OrganizationSummary(
                            m.getOrganization().getId(),
                            m.getOrganization().getName(),
                            m.getOrganization().getSlug(),
                            m.getRole().name()
                    ))
                    .toList();
            throw new OrganizationSelectionRequiredException(summaries);
        }

        Organization org = activeMembership.getOrganization();
        String role = activeMembership.getRole().name();
        String token = jwtService.generateToken(user.getId(), user.getEmail(), org.getId(), role);

        return AuthResponse.of(
                token,
                jwtService.getExpirationMs(),
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                org.getId(),
                org.getName(),
                role
        );
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse getCurrentUser(UUID userId) {
        UUID currentTenantId = TenantContext.getCurrentTenant();
        if (currentTenantId == null) {
            throw new AppException("No tenant context available", HttpStatus.UNAUTHORIZED);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException("User not found", HttpStatus.NOT_FOUND));

        Membership membership = membershipRepository.findByUserIdAndOrganizationId(userId, currentTenantId)
                .orElseThrow(() -> new AppException("User does not belong to active organization", HttpStatus.FORBIDDEN));

        return new CurrentUserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                membership.getOrganization().getId(),
                membership.getOrganization().getName(),
                membership.getRole().name()
        );
    }
}

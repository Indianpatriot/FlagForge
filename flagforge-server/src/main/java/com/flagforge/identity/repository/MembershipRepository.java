package com.flagforge.identity.repository;

import com.flagforge.identity.domain.Membership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {

    @Query("SELECT m FROM Membership m JOIN FETCH m.organization WHERE m.user.id = :userId")
    List<Membership> findAllByUserIdWithOrganization(@Param("userId") UUID userId);

    @Query("SELECT m FROM Membership m JOIN FETCH m.organization WHERE m.user.id = :userId AND m.organization.id = :orgId")
    Optional<Membership> findByUserIdAndOrganizationId(@Param("userId") UUID userId, @Param("orgId") UUID orgId);
}

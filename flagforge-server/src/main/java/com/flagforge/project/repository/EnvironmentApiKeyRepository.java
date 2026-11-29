package com.flagforge.project.repository;

import com.flagforge.project.domain.Environment;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EnvironmentApiKeyRepository {
    @Query("SELECT e FROM Environment e WHERE e.apiKeyHash = :hash")
    Optional<Environment> findByApiKeyHash(@Param("hash") String hash);
}

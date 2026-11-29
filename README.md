# FlagForge

> Multi-tenant feature flag and remote configuration engine (a mini LaunchDarkly) built with Java 21 and Spring Boot 3.

---

## Architecture Overview

FlagForge is designed from the ground up for strict multi-tenancy isolation and high-throughput flag evaluation:

- **Global Entities:** `organizations`, `users`, and `memberships` (with RBAC: `ADMIN`, `EDITOR`, `VIEWER`).
- **Tenant-Scoped Entities:** `projects`, `environments`, `flags`, and `flag_environment_configs`.
- **Database-Level Tenant Integrity:** Child tenant entities enforce composite foreign keys:
  - `(project_id, organization_id) REFERENCES projects(id, organization_id)`
  - `(flag_id, project_id) REFERENCES flags(id, project_id)`
  - `(environment_id, project_id) REFERENCES environments(id, project_id)`
  This prevents cross-tenant and cross-project data leakage at the relational database level.
- **Tenant Context Resolution:** 
  The `JwtAuthenticationFilter` validates the bearer token, extracts the `organization_id` claim, sets `TenantContext`, and routes the active tenant to Hibernate's `CurrentTenantIdentifierResolver`. The filter clears `TenantContext` in a `finally` block to protect against thread pool reuse leakage.

---

## Role-Based Access Control (RBAC) Matrix

Role authorization is enforced on controllers using Spring Security's `@PreAuthorize`:

| Role | Read (GET) | Create / Update (POST / PUT) | Delete / Key Rotation (DELETE / POST) |
|---|:---:|:---:|:---:|
| **VIEWER** | Yes | No (`403 Forbidden`) | No (`403 Forbidden`) |
| **EDITOR** | Yes | Yes | No (`403 Forbidden`) |
| **ADMIN** | Yes | Yes | Yes |

---

## API Key Security & Lifecycle

1. **Entropy & Generation:** Keys are generated via `SecureRandom` with 32 characters of high-entropy base62 characters formatted as `ff_<env-key>_<random>` (e.g., `ff_prod_k38Df01Nml82...`).
2. **Storage:** The database stores **only** a one-way `SHA-256` hash (`api_key_hash`) and a display prefix (`api_key_prefix` up to 12 chars). Plaintext keys are never persisted in the database.
3. **Single-Use Exposure:** The plaintext API key is delivered **only once** in the creation or rotation HTTP response body. All subsequent reads (`GET /projects/{id}/environments`) return `apiKeyPlaintext: null` and display only `apiKeyPrefix`.
4. **Rotation:** Calling `POST /api/v1/projects/{projectId}/environments/{envId}/api-key/rotate` (ADMIN only) invalidates the old key immediately by replacing the SHA-256 hash in a single atomic transaction and returning the new plaintext once.
5. **No Key Logging:** Plaintext API keys and JWTs are filtered and never logged in console or application logs.

---

## Running Locally

### 1. Prerequisites
- Java 21 JDK
- Maven 3.9+
- Docker & Docker Compose (or local PostgreSQL & Redis)

### 2. Environment Setup
```bash
cp .env.example .env
```

### 3. Start Backing Services (Docker)
```bash
docker compose up -d
```

### 4. Build and Verify
```bash
mvn clean test-compile
```

To run all unit and Testcontainers integration tests (requires Docker active):
```bash
mvn clean verify
```

### 5. Launch the Server
```bash
cd flagforge-server
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

---

## Step 4 Example cURL Commands

### 1. Signup (Admin User & Org)
```bash
curl -X POST http://localhost:8080/api/v1/auth/signup \
  -H "Content-Type: application/json" \
  -d '{
    "fullName": "Alice Engineer",
    "email": "alice@acme.test",
    "password": "Str0ngPassword!",
    "organizationName": "Acme Corp"
  }'
```

### 2. Create Project (Automatically creates dev, staging, prod)
```bash
curl -X POST http://localhost:8080/api/v1/projects \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Mobile Backend",
    "key": "mobile-backend",
    "description": "API flags for iOS & Android"
  }'
```

### 3. List Project Environments (Plaintext keys masked)
```bash
curl -X GET http://localhost:8080/api/v1/projects/<PROJECT_ID>/environments \
  -H "Authorization: Bearer <TOKEN>"
```

### 4. Rotate an Environment API Key (Returns new plaintext once)
```bash
curl -X POST http://localhost:8080/api/v1/projects/<PROJECT_ID>/environments/<ENV_ID>/api-key/rotate \
  -H "Authorization: Bearer <TOKEN>"
```

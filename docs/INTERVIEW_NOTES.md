# FlagForge: Interview Guide & Architecture Notes

## 1. 60-Second Elevator Pitch
"FlagForge is a multi-tenant feature flag and remote configuration engine inspired by LaunchDarkly, built on Java 21, Spring Boot 3, and PostgreSQL with Redis caching. It solves the critical engineering challenge of decoupling code deployment from feature release. I engineered strict tenant isolation through composite relational foreign keys and Hibernate `@TenantId`, preventing data leaks between organizations. To achieve sub-millisecond evaluation, FlagForge uses deterministic hashing with SHA-256 for monotonic percentage rollouts, Redis cache invalidation strictly tied to database transaction commits (`@TransactionalEventListener(AFTER_COMMIT)`), and a Server-Sent Events (SSE) streaming channel over Redis Pub/Sub to push flag changes to client SDKs in real time without polling."

---

## 2. 10 Likely Interview Questions with Model Answers

### Q1: Why did you choose Discriminator Column multi-tenancy over Database-per-tenant or Schema-per-tenant?
**Model Answer:** 
Database-per-tenant and schema-per-tenant models incur massive connection pool overhead and complicate Flyway schema migrations across hundreds of tenants. In FlagForge, I chose discriminator multi-tenancy (`organization_id` on every tenant table) paired with composite foreign keys `(project_id, organization_id)`. This keeps infrastructure costs and connection pools minimal while allowing the database engine itself to guarantee that an environment or flag cannot physically point to a project belonging to a different tenant.

### Q2: How did you implement tenant isolation, and what are the blind spots?
**Model Answer:** 
In `JwtAuthenticationFilter`, we extract the `organization_id` claim and set it in a `ThreadLocal`-backed `TenantContext`. Hibernate's `CurrentTenantIdentifierResolver` bridges `TenantContext` to Hibernate's `@TenantId`, automatically appending `WHERE organization_id = ?` to JPA and HQL queries. 
**Blind spot:** Native SQL queries (`@Query(nativeQuery = true)`) bypass Hibernate's AST parser completely. For native queries, developer vigilance is required to explicitly filter by tenant ID. Furthermore, the `ThreadLocal` must always be cleared in a `finally` block to prevent thread pool reuse leakage in servlet containers.

### Q3: Why does your cache invalidation run `@TransactionalEventListener(phase = AFTER_COMMIT)`?
**Model Answer:**
In high-concurrency systems, if you evict a Redis cache key *before* or *during* the database transaction, a concurrent thread reading the same key will experience a cache miss, query the database, read the *stale uncommitted data*, and write it back into Redis. When the original transaction finally commits, Redis is left with stale data indefinitely. In `CacheInvalidationListener`, using `AFTER_COMMIT` guarantees that cache eviction and Redis Pub/Sub change events only fire once the database state is definitively committed.

### Q4: How is percentage rollout implemented, and what is "rollout monotonicity"?
**Model Answer:**
In `RolloutBucketer`, we concatenate `flagKey + ":" + userKey` and compute an unsigned SHA-256 hash modulo 10,000 to assign the user a deterministic bucket from 0 to 9999. 
**Monotonicity** means that if an experiment is rolled out to 10% (buckets < 1000) and later increased to 20% (buckets < 2000), any user who received the new feature at 10% is guaranteed to still receive it at 20%. Because the hash is stable and deterministic, users never flip back and forth between variations as rollout percentages expand.

### Q5: Why did you return HTTP 404 instead of 403 when Alice tries to access Bob's project?
**Model Answer:**
Returning HTTP 403 Forbidden confirms to an unauthorized user or attacker that the specified UUID **exists** in the database, introducing an Insecure Direct Object Reference (IDOR) existence leakage vulnerability. In `ProjectService`, querying by both `id` and `organizationId` results in `Optional.empty()` if the resource belongs to another tenant, prompting a 404 Not Found that completely conceals the existence of foreign tenant assets.

### Q6: Why did you choose Server-Sent Events (SSE) over WebSockets for client SDK updates?
**Model Answer:**
WebSockets are bidirectional and operate over their own framing protocol (ws://), requiring custom heartbeat management and breaking through some corporate HTTP proxies. Feature flag updates are strictly **unidirectional** (server to client). SSE runs natively over HTTP/1.1 and HTTP/2, supports automatic browser and client reconnection out-of-the-box, works seamlessly with standard HTTP API gateways, and consumes fewer connection resources.

### Q7: Why do we store only the SHA-256 hash of API keys?
**Model Answer:**
API keys are machine credentials equivalent to passwords. Storing plaintext keys means any database backup leak or read replica compromise exposes every environment's keys. We generate 32 bytes of secure random entropy (`ff_<env>_<random>`), store the SHA-256 hash and a 12-character prefix for UI identification, and return the plaintext **strictly once** upon generation or rotation. Incoming SDK requests are authenticated by hashing `X-Environment-Key` and matching against `api_key_hash`.

### Q8: What is optimistic locking, and how is it used in FlagForge?
**Model Answer:**
`FlagEnvironmentConfig` has a `@Version Long version` column. When a team member updates flag targeting rules or values, the frontend sends the known version in an `If-Match: "<version>"` header. If another administrator updated the flag concurrently, the version increments and the database update affects 0 rows, triggering an `OptimisticLockingFailureException`. FlagForge translates this to an RFC 7807 `409 Conflict ProblemDetail`, preventing accidental overwrites of complex targeting rules.

### Q9: Why did you build the rule evaluator as a pure, framework-free class?
**Model Answer:**
In `RuleEvaluator`, the core evaluation logic uses the Strategy Pattern (`OperatorStrategy`) and is completely decoupled from Spring, JPA, or web annotations. This architecture provides two major advantages:
1. **Sub-millisecond unit testability:** We test complex condition trees, regexes, numerical comparisons, and rollout logic in pure JUnit tests in microseconds without booting Spring Context.
2. **SDK portability:** The exact same evaluation class can be packaged into the client-side `flagforge-spring-boot-starter` to perform in-memory evaluations locally without making HTTP calls.

### Q10: How does FlagForge ensure that Redis outages do not take down the feature flag platform?
**Model Answer:**
In `CacheService`, all Redis operations (`get`, `put`, `evict`) are wrapped in `try-catch` blocks that catch `Exception`. If Redis is down, FlagForge logs a warning, increments the `flagforge.cache.misses` Micrometer metric, and gracefully falls back to querying PostgreSQL directly. For SSE, `SseStreamManager` falls back to in-memory local broadcasting if Redis Pub/Sub publishing fails.

---

## 3. Real Bugs Encountered & How They Were Resolved

1. **Hibernate Composite Foreign Key Mismatch:**
   - *Problem:* Environments table referenced `(project_id, organization_id)`, but PostgreSQL threw a foreign key constraint error.
   - *Resolution:* Added `CONSTRAINT uk_projects_id_org UNIQUE (id, organization_id)` on the `projects` table to allow composite foreign key references.
2. **ThreadLocal Memory & Tenant Leakage:**
   - *Problem:* Under connection reuse, requests in servlet worker threads inherited the previous request's tenant ID.
   - *Resolution:* Placed `TenantContext.clear()` in the `finally` block of `JwtAuthenticationFilter` and `ApiKeyAuthenticationFilter`.
3. **Optimistic Locking Conflict During Rapid Updates:**
   - *Problem:* Concurrent flag updates caused `OptimisticLockingFailureException` to surface as unhandled 500 errors.
   - *Resolution:* Caught `OptimisticLockingFailureException` in `FlagService` and re-threw as `ResourceConflictException`, returning clean RFC 7807 `409 Conflict ProblemDetail`.

---

## 4. Resume-Ready Bullet Points

- **Engineered FlagForge**, a multi-tenant feature flag & remote config platform in Java 21 & Spring Boot 3, supporting RBAC (Admin/Editor/Viewer) and strict tenant isolation via composite relational keys and Hibernate `@TenantId`.
- **Architected a high-throughput evaluation engine** featuring deterministic monotonic percentage rollouts (SHA-256 bucketing) and multi-attribute rule targeting using the Strategy pattern.
- **Implemented sub-millisecond snapshot caching** with Redis and transaction-safe invalidation (`@TransactionalEventListener(AFTER_COMMIT)`), paired with SSE streaming over Redis Pub/Sub for live SDK synchronization.
- **Developed a production-style Spring Boot Starter SDK** with custom AutoConfiguration, an `@FeatureFlag` AOP aspect, ETag polling, and client-side metrics via Micrometer.

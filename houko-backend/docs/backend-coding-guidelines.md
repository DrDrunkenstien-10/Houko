# Backend Coding Guidelines

**Stack:** Java, Maven, Spring Boot, PostgreSQL, Clerk  
**Goal:** Build secure, reliable, maintainable backend software. Follow existing sound project conventions; do not add complexity without a clear need.

## 1. Before coding
- Inspect the relevant modules, `pom.xml`, configuration, migrations, API contracts, and tests before making changes.
- Make the smallest coherent change. Avoid unrelated refactoring, speculative abstractions, and unnecessary dependencies.
- Preserve existing behavior and API compatibility. Call out breaking changes and state assumptions when requirements are unclear.
- Never claim a build or test passed unless you actually ran it.

## 2. Architecture
- Prefer a **modular monolith**, organized by business capability (e.g. `transaction`, `report`, `dashboard`), not only by technical layer.
- Keep each module responsible for its business rules and data access. Expose intentional module APIs; do not access another module's repositories or internal entities directly.
- Avoid circular dependencies. Keep shared code small and genuinely cross-cutting.
- Within modules, separate responsibilities as appropriate: API/controller + DTOs, application/services, domain/models, infrastructure/repositories, mappers, validators, and exceptions. Do not create empty or unnecessary packages.
- Keep controllers thin, business logic in services/domain, and persistence concerns in repositories.
- Do not expose JPA entities through REST APIs. Use explicit request/response DTOs.

## 3. Java, Maven, and Spring Boot
- Use a supported Java LTS version compatible with the project's Spring Boot version. Keep versions consistent across Maven, CI, and deployment.
- Use Maven Wrapper and Spring Boot dependency management. Avoid unnecessary dependencies and unmanaged version overrides.
- Prefer constructor injection, immutable fields where practical, clear names, and small cohesive methods.
- Externalize configuration; never hard-code secrets or environment-specific values.
- Put transaction boundaries at application/service use-case level. Keep transactions short and avoid slow network calls inside them.
- Use `BigDecimal` for money and `java.time` for dates/times. Define currency, rounding, and timezone conventions explicitly.
- Use typed configuration (`@ConfigurationProperties`) and validate required configuration at startup.

## 4. REST APIs
- Use resource-oriented URLs and correct HTTP semantics/status codes. Never use `GET` for state changes.
- Validate input at the API boundary (Jakarta Bean Validation) and enforce business invariants in the application/domain layer.
- Use consistent response DTOs and error responses (prefer RFC 9457 Problem Details where appropriate).
- Support pagination, bounded page sizes, validated filters, and allowlisted sort fields for collection endpoints.
- Handle concurrent updates and retries safely; use idempotency keys for consequential operations where needed.
- Maintain OpenAPI documentation if the project uses it. Consider API compatibility before changing contracts.

## 5. Clerk security
- Verify Clerk JWTs server-side using Spring Security Resource Server or a maintained equivalent. Validate signature via Clerk JWKS and required claims (`iss`, `exp`, `nbf`, and `aud` when configured). Never trust merely decoded tokens.
- Configure the expected issuer/domain per environment; fail closed on invalid tokens or missing security configuration.
- Use verified JWT `sub` as the external identity key—not email. Map it to a local user record if the application needs one.
- Enforce authorization on every protected operation. Derive identity from the verified principal; never trust client-supplied owner/user IDs or roles.
- Scope user/tenant data queries to the authenticated identity. Prevent IDOR/BOLA and cross-user data access.
- Verify Clerk webhook signatures; make webhook processing durable and idempotent, and tolerate retries/duplicate or out-of-order events.
- Configure explicit CORS origins. Assess CSRF based on the actual authentication mechanism. Never log tokens, cookies, or secrets.

## 6. PostgreSQL and persistence
- Use Flyway or Liquibase (follow the project's existing choice) for every schema change. Never use Hibernate `ddl-auto=update` in production.
- Protect integrity with database constraints, foreign keys, unique keys, and appropriate indexes.
- Use parameterized queries; never concatenate untrusted input into SQL.
- Prevent N+1 queries; inspect generated SQL and use projections/fetch strategies where appropriate.
- Use transactions for atomic operations, and optimistic locking or suitable locking for concurrent updates.
- Store monetary values with intentional `NUMERIC` precision/scale; use consistent UTC timestamp conventions.
- Use pagination and sensible connection/query timeouts. Optimize based on measured query plans and performance.

## 7. Security, performance, and resilience
- Apply least privilege and deny access by default. Validate untrusted input and explicitly map writable request fields to prevent mass assignment.
- Keep secrets in a secret manager or protected environment variables. Never commit credentials or production data.
- Use HTTPS outside local development. Set request/payload limits and timeouts.
- Retry only transient failures, with bounded attempts/backoff, and only when operations are safe to retry. Make writes idempotent where necessary.
- Avoid unbounded queries, background tasks without failure handling, and caching without a clear invalidation strategy.
- Keep dependencies patched. Never disable security or TLS checks to make development/tests pass.

## 8. Logging and observability
- Use SLF4J with parameterized, meaningful logs at service and integration boundaries. Do not use `System.out`, print stack traces, or log every trivial method.
- Centralize request/correlation IDs and HTTP access logging with a filter/interceptor; redact sensitive headers and data.
- Never log passwords, tokens, secrets, payment details, or unnecessary personal data. Avoid duplicate exception logging.
- Use AOP only when it provides a clear benefit; do not hide business logic in aspects.
- Add useful health checks and metrics for request latency/errors, JVM, database pools, and external dependencies. Avoid high-cardinality labels such as user IDs.

## 9. Errors, tests, and documentation
- Handle API errors consistently (e.g. `@RestControllerAdvice`). Return safe client messages; never expose stack traces, SQL, or internal details.
- Test important business rules, validation, API contracts, persistence/migrations, authentication, authorization, and user/tenant isolation.
- Use unit tests for isolated logic and integration tests for Spring/PostgreSQL behavior. Prefer Testcontainers for PostgreSQL tests when available.
- Cover success, failure, boundary, duplicate-request, and relevant concurrency scenarios. Keep tests deterministic.
- Document non-obvious business rules, module boundaries, setup, environment variables, migrations, and operational/security assumptions. Keep README/OpenAPI examples current.

## 10. Required agent workflow
1. Inspect the existing implementation and conventions.
2. Plan the smallest safe change, including security, data, and compatibility impact.
3. Implement within the owning module.
4. Add/update relevant tests and migrations.
5. Run focused tests and the appropriate Maven checks (normally `./mvnw verify`).
6. Review for authorization gaps, data leaks, unsafe SQL, secret exposure, N+1 queries, and breaking changes.
7. Summarize changes, assumptions, migration/configuration steps, and the exact checks run/results.

**Definition of done:** The change works, respects module boundaries, enforces server-side validation and authorization, includes required migrations/tests/docs, leaks no sensitive data, and reports any unresolved risks or failed checks.
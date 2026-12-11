# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Repository layout

The repo root holds one subproject so far: `houko-backend/`, a Spring Boot 4.2 / Java 21 Maven project. Run all Maven commands from `houko-backend/`.

The backend is still the generated Spring Initializr skeleton. It has only `HoukoBackendApplication` (package `com.houko.houko`) and a `contextLoads` test, and its sole dependency is `spring-boot-starter`. There is no web layer, database or security yet.

## Commands (run in `houko-backend/`)

```bash
./mvnw spring-boot:run                 # run the app
./mvnw verify                          # full build + tests (the expected pre-done check)
./mvnw test                            # tests only
./mvnw test -Dtest=ClassName           # single test class
./mvnw test -Dtest=ClassName#method    # single test method
./mvnw package                         # build the jar into target/
```

## Coding guidelines

[houko-backend/docs/backend-coding-guidelines.md](houko-backend/docs/backend-coding-guidelines.md) is the binding guide for backend work. Read it before you make non-trivial changes. Its key points:

- **Target stack:** Java, Maven, Spring Boot, PostgreSQL and Clerk auth. Postgres, Clerk, a migration tool and the web starter are not in `pom.xml` yet. Add them only when a task needs them.
- **Architecture:** a modular monolith, with packages by business capability (e.g. `transaction`, `report`, `dashboard`) rather than by technical layer. A module must not reach into another module's repositories or entities. Keep controllers thin. Never expose JPA entities over REST; use request and response DTOs.
- **Conventions:** use constructor injection, `BigDecimal` for money, `java.time` with UTC, `@ConfigurationProperties` for config, and transactions at the service level. Log through SLF4J and never use `System.out`.
- **Auth:** verify Clerk JWTs server-side through the JWKS, using Spring Security Resource Server. Use the JWT `sub` as the identity, not the email. Scope every query to the authenticated user.
- **Persistence:** Flyway or Liquibase for every schema change, never `ddl-auto=update`. Use Testcontainers for Postgres integration tests.
- **Workflow:** make the smallest change inside the owning module, add tests and migrations, run `./mvnw verify`, then report exactly which checks you ran and their results.

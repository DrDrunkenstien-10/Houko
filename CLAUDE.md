# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Product

Houko is a personalised multi-sport tracker (Cricket, Football, Formula 1 and Chess), delivered as a responsive web app / PWA. Users follow sports, competitions, and teams or players. They get a dashboard (upcoming, live, recent results, standings) and push reminders 1h and 24h before events. Sports data comes from third-party providers: APIs, open datasets and permitted scrapers.

Source documents in `houko-backend/docs/`:
- [requirements/Houko PRD.md](houko-backend/docs/requirements/Houko%20PRD.md) sets the MVP scope. Section 5 lists what's excluded, e.g. detailed event pages, email notifications and custom reminder times. Don't build excluded features.
- [database/Houko DB Design Document.md](houko-backend/docs/database/Houko%20DB%20Design%20Document.md) is the PostgreSQL schema (v1.1, **frozen**): 22 tables and their constraints and indexes. Change the structure only through versioned migrations, and only for the reasons in its section 21. Ask before deviating from it.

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
- **Architecture:** a modular monolith, with packages by business capability rather than by technical layer. The DB design groups its tables into User Management, Sports Catalogue, User Preferences, Events and Results, Standings, Notifications and Data Integrations; these are the natural candidate modules. A module must not reach into another module's repositories or entities. Keep controllers thin. Never expose JPA entities over REST; use request and response DTOs.
- **Conventions:** use constructor injection, `BigDecimal` for money, `java.time` with UTC, `@ConfigurationProperties` for config, and transactions at the service level. Log through SLF4J and never use `System.out`.
- **Auth:** verify Clerk JWTs server-side through the JWKS, using Spring Security Resource Server. Use the JWT `sub` as the identity, not the email. Scope every query to the authenticated user.
- **Persistence:** the ORM and the migration tool (Flyway or Liquibase) are not chosen yet, so ask before picking one. Every schema change goes through migrations, never `ddl-auto=update`. Use Testcontainers for Postgres integration tests.
- **Workflow:** make the smallest change inside the owning module, add tests and migrations, run `./mvnw verify`, then report exactly which checks you ran and their results.

## Domain rules that span modules

These come from the PRD and DB design. Several features depend on each one.

- **Identity:** Clerk owns all authentication; Houko stores no passwords. `profiles.id` is the Clerk user ID (`TEXT`), and every other table uses a UUID primary key. Profiles are created, updated and deleted by verified Clerk webhooks, which must be idempotent. A created profile also gets default notification preferences (all on), and the default timezone is `Asia/Kolkata`. Deleting a user cascades to their preferences, subscriptions and notification records, but never to sports data.
- **Two kinds of following:** following a competition (`user_competitions`) brings in its fixtures, results and standings. Following a team or player (`user_follows`) is *global*: it covers that entity in every competition, without following those competitions. The dashboard and reminders take the union of both and must deduplicate events.
- **One model for all sports:** teams and players share `entities` (`TEAM`/`PERSON`). Sport-specific detail lives in JSONB columns (`sport_data`, `result_summary`, `statistics`, `metadata`); use JSONB only for fields that don't need relational queries. Multi-level events (F1 weekend → sessions, chess tournament → round → game) use `events.parent_event_id`.
- **Integrity in the database:** constraints must block cross-sport links and an event whose season belongs to another competition. Use `NULLS NOT DISTINCT` (or `COALESCE` indexes) where `season_id` is nullable.
- **Providers stay replaceable:** never use external IDs as primary keys. Map them through `external_id_mappings` (its `internal_id` is polymorphic, not a foreign key). Sync must never delete historical events or results.
- **Standings:** keep only the latest snapshot. Replace the entries inside one transaction.
- **Reminders:** `notification_jobs` is unique on `(user_id, event_id, reminder_offset_minutes)`, and the offset is 60 or 1440. When an event's schedule changes, recalculate its pending jobs. Just before sending, re-check the event's latest time and status and the user's preferences. Push is the only channel.
- **Time:** store all timestamps as UTC `TIMESTAMPTZ`; convert to the user's timezone only for display and scheduling.

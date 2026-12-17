# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Product

Houko is a personalised multi-sport tracker (Cricket, Football, Formula 1 and Chess), delivered as a responsive web app / PWA. Users follow sports, competitions, and teams or players. They get a dashboard (upcoming, live, recent results, standings) and push reminders 1h and 24h before events. Sports data comes from third-party providers: APIs, open datasets and permitted scrapers.

Source documents in `houko-backend/docs/`:
- [requirements/Houko PRD.md](houko-backend/docs/requirements/Houko%20PRD.md) sets the MVP scope. Section 5 lists what's excluded, e.g. detailed event pages, email notifications and custom reminder times. Don't build excluded features.
- [database/Houko DB Design Document.md](houko-backend/docs/database/Houko%20DB%20Design%20Document.md) is the PostgreSQL schema (v1.3, **frozen**): 23 tables and their constraints and indexes. Change the structure only through versioned migrations, and only for the reasons in its section 21. Ask before deviating from it.

## Repository layout

The repo root holds two subprojects:
- `houko-backend/`: a Spring Boot 4.2 / Java 17 Maven project. Run all Maven commands from `houko-backend/`.
- `houko-frontend/`: a React 19 + Vite 8 + TypeScript PWA (npm). Run all npm commands from `houko-frontend/`. Styled with Tailwind CSS v4.

The backend (package `com.houko.houko`) has Spring MVC, Spring Security as a Clerk JWT resource server, Spring Data JPA and Flyway. Modules so far:
- `auth/`: `SecurityConfig` and the Clerk JWT validators. `auth/webhook/` holds the Clerk webhook endpoint (`POST /api/v1/webhooks/clerk`, the only unauthenticated route) and the hand-written Svix signature check.
- `profile/`: the `profiles` and `deleted_users` tables and `GET /api/v1/me`. Other modules use it only through `ProfileService`.
- `catalogue/`: the `sports`, `competitions`, `seasons`, `entities` and `competition_entities` tables, all seeded by migration until a data provider exists (provider sync will map onto these rows through `external_id_mappings`; the team/player seed is illustrative). It serves `GET /api/v1/sports`, `GET /api/v1/competitions?sport=…` and `GET /api/v1/competitions/entities?competition=<id>&…`. The last returns each competition's current-season (or season-independent) teams and players, grouped by competition. Composite foreign keys block cross-sport memberships and a season from another competition. `SportEntity` maps `entities` without its `metadata`, and memberships are read with a native query, so `seasons` and `competition_entities` have no JPA entities. API clients address sports by slug, since UUIDs differ per database, and competitions by id, since their slug is unique only within a sport. `Competition` holds `sportId` as a plain column, not a JPA relation; responses fill in `sportSlug` with one lookup. Other modules use it only through `CatalogueService`.
- `preference/`: the `user_sports`, `user_competitions` and `user_follows` tables, with `GET`/`PUT /api/v1/me/sports`, `/api/v1/me/competitions` and `/api/v1/me/follows`.
  - Each PUT replaces the whole selection. Sports and competitions need at least one item; follows may be empty, because following teams and players is optional.
  - A competition, team or player must be in one of the user's selected sports (400 otherwise).
  - Saving sports unfollows every competition, team and player in a dropped sport, in the same transaction. The frontend warns about this first, using `sportSlug` on the user's follows, so there's no preview endpoint.
  - Following a team or player is global: unfollowing a competition leaves team/player follows alone.
  - The DB design groups `user_sports` under User Management, but this module owns all the user-preference tables so these cross-table rules stay inside one module.
  - `FollowerService` is the public API: who follows a competition, or any of some teams and players.
- `event/`: the `events` and `event_participants` tables. Nothing writes them yet: until provider sync exists, rows come from tests (`EventFixture`) or manual SQL. The results tables don't exist yet either. Other modules use it only through `EventService`.
- `notification/`: event reminders, and the `user_notification_preferences`, `push_subscriptions`, `notification_jobs` and `notification_history` tables. It serves `GET`/`PUT /api/v1/me/notification-preferences`, `PUT /api/v1/me/push-subscriptions` and `GET /api/v1/push/public-key`.
  - `ReminderScheduler` calls `ReminderService.run(now)` every minute. Reminders are decided **at their due time**, not planned ahead: each run finds events whose reminder came due in the last 30 minutes, creates jobs, claims them, re-checks them and sends. So changes to schedules, follows or preferences need no recalculation code. Don't add any.
  - Competition followers are reminded of `MATCH`, `QUALIFYING`, `SPRINT`, `RACE` and `ROUND`; followers of a participant also of `GAME`. Any other event type, such as `PRACTICE`, sends nothing, so a provider must map to these names.
  - A sent or failed job is never repeated. A crash while sending fails the job, because a missed reminder is better than a duplicate.
  - Push endpoints come from clients and the server calls them, so `PushSubscriptionValidator` allows only the browsers' push services. Treat endpoints as secrets: never log them.
  - Default preferences are created by listening to `ProfileSaved`, which `ProfileService` publishes. That keeps `profile/` from depending on this module.
- `common/`: `GlobalExceptionHandler`, the single `@RestControllerAdvice`. It returns Problem Details and turns unexpected errors into a generic 500.

Modules stay flat (one package each, no controller/service/repository subpackages). That lets entities and repositories be package-private, so Java enforces module boundaries. Split a module only once it grows large.

Errors: a module exception extends Spring's `ErrorResponseException` with its own status (e.g. `ProfileNotFoundException` is 404). Don't add `@ExceptionHandler` methods to controllers, and don't make `common/` import module classes.

Configuration comes from environment variables: `DB_URL` (default `jdbc:postgresql://localhost:5432/houko`), `DB_USERNAME`, `DB_PASSWORD`, `CLERK_ISSUER` (the Clerk Frontend API URL), `CLERK_WEBHOOK_SECRET` (`whsec_…`) `VAPID_PUBLIC_KEY` and `VAPID_PRIVATE_KEY` (from `npx web-push generate-vapid-keys`), `VAPID_SUBJECT` (a `mailto:` or `https:` contact for the push services) and optionally `CLERK_AUTHORIZED_PARTIES` (comma-separated frontend origins). The app won't start without the two Clerk values and the three VAPID values. Changing the VAPID keys invalidates every subscription until each user next opens the app.

## Commands (run in `houko-backend/`)

```bash
./mvnw spring-boot:run                 # run the app
./mvnw verify                          # full build + tests (the expected pre-done check)
./mvnw test                            # tests only
./mvnw test -Dtest=ClassName           # single test class
./mvnw test -Dtest=ClassName#method    # single test method
./mvnw package                         # build the jar into target/
```

Tests start Postgres in Docker through Testcontainers, so Docker must be running. Integration tests use the `@IntegrationTest` annotation in `src/test/.../support/`. It replaces Clerk's JWKS with a local RSA key (`TestJwtConfig.token(...)` mints tokens), and `SvixSigner` signs test webhooks. The reminder schedule is off in tests (`houko.reminders.scheduling-enabled=false`); they call `ReminderService.run` with their own time and a fake `PushSender`.

## Frontend commands (run in `houko-frontend/`)

```bash
npm run dev                  # dev server on http://localhost:3000; proxies /api to the backend on :4000
npm run build                # type-check (tsc -b) + production build into dist/, including the service worker
npm run lint                 # oxlint
npm test                     # Vitest + Testing Library (jsdom)
npm run preview              # serve dist/ on :3000 (use this to check PWA/service-worker behaviour)
npm run generate-pwa-assets  # regenerate icons in public/ from public/favicon.svg
```

Port 3000 matches `houko.clerk.authorized-parties` in the backend's local profile. The backend runs on :4000 because :8080 is taken by another local project. `npm run dev` needs `VITE_CLERK_PUBLISHABLE_KEY` in `houko-frontend/.env.local` (see `.env.example`).

Frontend structure (`src/`), by feature like the backend:
- `main.tsx`: `BrowserRouter` → `auth/ClerkWithRouter` (`ClerkProvider` wired to React Router) → `App`.
- `App.tsx`: header and routes. `/sign-in/*` and `/sign-up/*` are Clerk's `<SignIn>`/`<SignUp>` (forgot password included). `/` is the home page. App pages are wrapped in `auth/RequireAuth`, which redirects signed-out users to `/sign-in?redirect_url=<router location>`. Don't use Clerk's `<RedirectToSignIn>`: it reads the browser URL, which during sign-out is already `/sign-in`, so signing in again loops back to the sign-in page. Account management (sign out, password, delete account) is Clerk's `<UserButton>` in the header, which opens "Manage account" as a modal. `/settings` is our own page (PRD 3.7), linked from the header; it has only notification preferences so far.
- `api/client.ts`: `apiFetch(path, getToken)` sends the Clerk token as a bearer token and throws `ApiError` (with the backend's Problem Details) on non-2xx. Pass it `useAuth().getToken`. `saveErrorMessage` turns a 404 on save (the profile isn't created yet) into "try again in a moment".
- `profile/`: `useProfile` loads `GET /api/v1/me`. A 404 right after sign-up means Clerk's webhook hasn't created the profile yet, so it retries every 2 s up to 5 times.
- `preference/`: onboarding, which is also where users change their choices until the settings page covers them.
  - `sports.ts`, `competitions.ts` and `follows.ts` hold the API helpers.
  - The steps go `SportsOnboardingPage` (`/onboarding/sports`) → `CompetitionsOnboardingPage` (`/onboarding/competitions`) → `TeamsOnboardingPage` (`/onboarding/teams`) → `/`.
  - `RequireOnboarding` wraps `/` and sends the user to the first step with an empty selection: an empty selection means that step isn't done, because the backend never stores one. The teams step is optional, so it isn't gated: **Skip for now** leaves without saving, and Continue may save an empty list.
  - The teams page groups teams and players by followed competition; an entity in two competitions has a card in each, sharing one checked state. Follows outside those competitions show under "Also following", so saving the whole list never drops a follow the user couldn't see.
  - If unchecking a sport would unfollow competitions, teams or players, the sports page shows an inline `role="alertdialog"` panel listing them: "Remove and continue" or "Cancel".
  - The competitions page loads all competitions and filters them to the user's sports itself, so its three requests run in parallel.
- `notification/`: event reminders.
  - `push.ts` subscribes this browser. `usePushSync` (in `App`) registers it for whoever is signed in and unsubscribes it once signed out, so a shared browser never shows the previous user's reminders. Subscription changes run one at a time; overlapping ones would subscribe the browser twice.
  - `SettingsPage` has the account's three switches and this browser's status; `ReminderPrompt` is the dismissible card on the home page. Ask for permission only from a click.
  - `reminderText.ts` formats the notification in the service worker, in the device's timezone.
- Styling: Tailwind v4 through `@tailwindcss/vite`. `src/index.css` defines semantic colour tokens (`--background`, `--surface`, `--foreground`, `--muted-foreground`, `--border`, `--input`, `--primary`, `--danger`) with light/dark values from `prefers-color-scheme`, exposed as Tailwind colours (`bg-surface`, `text-muted-foreground`, …). Use these tokens, not raw palette colours. Clerk's components keep Clerk's default colours, and the token values are copied from what that default theme renders (neutral greys; charcoal primary in light mode, white in dark), so the app matches Clerk. `auth/clerkAppearance.ts` only sets the font, corner radius and the `clerk` CSS layer, which sits below Tailwind's utilities. Shared UI lives in `components/` (`Logo`, `Spinner`, `ErrorAlert`, `SelectableCard`: a checkbox styled as a card).
- Tests mock `@clerk/react` with `src/test-utils/clerkMock.tsx` (`vi.mock('@clerk/react', …)`, with `clerkAuth` holding the signed-in state) and stub `fetch`.

React Router is v7, not v8: v8 needs Node ≥ 22.22 and this machine has 22.17. The PWA comes from `vite-plugin-pwa` (`injectManifest`, auto-update). Our service worker, `src/sw.ts`, caches the app shell, never serves `/api/` from the cache, and shows push reminders. It has its own `tsconfig.sw.json`. `npm run dev` has no service worker, so test reminders with `npm run build && npm run preview`.

## Git workflow

`main` holds only stable code. Never commit to it directly. Do each piece of work on a short-lived branch off `main`, named by type with a short kebab-case description:

- `feature/<name>`: new functionality, e.g. `feature/sports-selection`
- `bugfix/<name>`: bug fixes
- `refactor/<name>`: restructuring without behaviour change
- `chore/<name>`, `docs/<name>`, `test/<name>`: build/config, documentation, tests only

Merge into `main` only once `./mvnw verify` passes (backend changes) and `npm run lint && npm test && npm run build` passes (frontend changes), then delete the branch.

## Coding guidelines

[houko-backend/docs/backend-coding-guidelines.md](houko-backend/docs/backend-coding-guidelines.md) is the binding guide for backend work. Read it before you make non-trivial changes. Its key points:

- **Target stack:** Java, Maven, Spring Boot, PostgreSQL and Clerk auth. Add other dependencies only when a task needs them.
- **Architecture:** a modular monolith, with packages by business capability rather than by technical layer. The DB design groups its tables into User Management, Sports Catalogue, User Preferences, Events and Results, Standings, Notifications and Data Integrations; these are the natural candidate modules. A module must not reach into another module's repositories or entities. Keep controllers thin. Never expose JPA entities over REST; use request and response DTOs.
- **Conventions:** use constructor injection, `BigDecimal` for money, `java.time` with UTC, `@ConfigurationProperties` for config, and transactions at the service level. Log through SLF4J and never use `System.out`.
- **Auth:** verify Clerk JWTs server-side through the JWKS, using Spring Security Resource Server. Use the JWT `sub` as the identity, not the email. Scope every query to the authenticated user.
- **Persistence:** Spring Data JPA and Flyway. Every schema change is a new `src/main/resources/db/migration/V<n>__*.sql`; never edit an applied migration. Hibernate runs with `ddl-auto=validate`, so `TEXT` columns need `@Column(columnDefinition = "text")`. Upserts that must be idempotent use native `INSERT … ON CONFLICT` queries.
- **Workflow:** make the smallest change inside the owning module, add tests and migrations, run `./mvnw verify`, then report exactly which checks you ran and their results.

## Domain rules that span modules

These come from the PRD and DB design. Several features depend on each one.

- **Identity:** Clerk owns all authentication; Houko stores no passwords. `profiles.id` is the Clerk user ID (`TEXT`), and every other table uses a UUID primary key. Profiles are created, updated and deleted by verified Clerk webhooks, which must be idempotent. A deletion records the ID in `deleted_users`. Later `user.created`/`user.updated` events for that ID are ignored, so out-of-order webhooks can't resurrect a profile. Events older than `profiles.clerk_updated_at` are ignored too, so stale data can't overwrite newer data. Writes for one user are serialized with an advisory lock. A created profile also gets default notification preferences (all on), and the default timezone is `Asia/Kolkata`. Deleting a user cascades to their preferences, subscriptions and notification records, but never to sports data.
- **Two kinds of following:** following a competition (`user_competitions`) brings in its fixtures, results and standings. Following a team or player (`user_follows`) is *global*: it covers that entity in every competition, without following those competitions. The dashboard and reminders take the union of both and must deduplicate events.
- **One model for all sports:** teams and players share `entities` (`TEAM`/`PERSON`). Sport-specific detail lives in JSONB columns (`sport_data`, `result_summary`, `statistics`, `metadata`); use JSONB only for fields that don't need relational queries. Multi-level events (F1 weekend → sessions, chess tournament → round → game) use `events.parent_event_id`.
- **Integrity in the database:** constraints must block cross-sport links and an event whose season belongs to another competition. Use `NULLS NOT DISTINCT` (or `COALESCE` indexes) where `season_id` is nullable.
- **Providers stay replaceable:** never use external IDs as primary keys. Map them through `external_id_mappings` (its `internal_id` is polymorphic, not a foreign key). Sync must never delete historical events or results.
- **Standings:** keep only the latest snapshot. Replace the entries inside one transaction.
- **Reminders:** `notification_jobs` is unique on `(user_id, event_id, reminder_offset_minutes)`, and the offset is 60 or 1440. When an event's schedule changes, recalculate its pending jobs. Just before sending, re-check the event's latest time and status and the user's preferences. Push is the only channel.
- **Time:** store all timestamps as UTC `TIMESTAMPTZ`; convert to the user's timezone only for display and scheduling.

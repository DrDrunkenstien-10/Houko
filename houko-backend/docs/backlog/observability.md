# Observability backlog

Logging and monitoring work that's still missing from the backend. We'll pick it up once the MVP features are done. The tasks are in priority order. Each one measures the code against section 8 of [backend-coding-guidelines.md](../backend-coding-guidelines.md), "Logging and observability".

Already in place (audited 2026-12-14): every log goes through SLF4J, with no `System.out` and no `printStackTrace`. `GlobalExceptionHandler` logs each unexpected exception exactly once and sends the client a generic 500. No log contains tokens, signatures, webhook bodies or secrets.

Do these tasks on a branch such as `chore/observability`, and run `./mvnw verify` before merging.

## 1. Health checks and metrics

**Gap:** there's no `spring-boot-starter-actuator`. A deployment has no health endpoint to probe, and there are no metrics for request latency and errors, the JVM, or the database connection pool.

**Do:**
- Add `spring-boot-starter-actuator`.
- Expose `health` without authentication. It must report the database status. Update `SecurityConfig` so this one path is public.
- Expose `metrics`, plus a scrape endpoint such as Prometheus once a monitoring stack is chosen. Keep these behind authentication or on a separate management port. Expose no other actuator endpoints.
- Keep metric tags low-cardinality: never tag by user ID, and tag by URI template, not by raw path.

**Done when:** an integration test gets `200` and `UP` from the health endpoint without a token, and the other actuator endpoints are either unreachable or need authentication.

## 2. Request IDs and access logging

**Gap:** nothing ties together the log lines from one request, and nothing records each request's method, path, status and duration.

**Do:**
- Add one servlet filter (in `common/`) that:
  - reads an incoming `X-Request-Id` (reject it if it is too long or contains unexpected characters) or generates one;
  - puts it in the SLF4J MDC and returns it in the response header;
  - logs one access line per request with the method, the path template, the status and the duration in ms.
- Register it ahead of the Spring Security filters so `401`/`403` responses are logged too.
- Never log the `Authorization` or `svix-signature` headers, cookies or request bodies.
- Add the MDC request ID to the log pattern.

**Done when:** a test checks that the response carries `X-Request-Id`, that an incoming ID is reused, and that an unauthenticated request still produces an access log line.

## 3. Webhook outcomes in the logs

**Gap:** `ClerkWebhookController` logs only rejected and ignored deliveries. A profile created, updated or deleted leaves no trace. `ProfileRepository.upsertUnlessDeletedOrStale` returns `void`, so even the code can't tell when an event was dropped as stale or because the user was already deleted. A question like "why didn't my display name update?" can't be answered.

**Do:**
- Make the upsert return the number of affected rows, and have `ProfileService` report whether the event was applied or ignored.
- Log one INFO line per processed webhook: the event type, the Svix message ID, the Clerk user ID and the outcome (`applied` / `ignored: stale` / `ignored: user deleted`). Logging the Clerk user ID is fine because it's pseudonymous; never log the display name or the email.

**Done when:** tests in `ClerkWebhookTest` cover the applied, stale and deleted-user outcomes.

## 4. Business-event logs in feature modules

**Gap:** `catalogue/` and `preference/` log nothing. For catalogue reads that's correct. A user changing their sport selection is a state change worth recording.

**Do:**
- Log one INFO line in `UserSportService` when a selection is replaced: the user ID and the new sport slugs.
- Apply the same rule to modules added later: log state changes and calls to external providers (sync runs, failures, retries, counts), never routine reads.
- First check whether the access log from task 2 already gives enough detail, so lines aren't duplicated.

## 5. Structured (JSON) logs for deployed environments

**Gap:** logs are plain text, so a log platform can't index fields such as the request ID or the user ID.

**Do:**
- Turn on Spring Boot's built-in structured logging (`logging.structured.format.console=ecs` or `logstash`) in the deployed profile only. Local runs keep plain text. No extra dependency is needed.
- Check that MDC fields (the request ID) appear as JSON fields.

## 6. Monitoring auth failures

**Gap:** Spring Security returns `401` before application code runs and logs nothing, so a burst of bad tokens or forged webhooks goes unnoticed.

**Do:**
- Rely on the access log (task 2) and the HTTP metrics (task 1), filtered by status, instead of logging each failure.
- Once there's alerting, add alerts on the rates of `401` responses and rejected webhooks.
- The rejected-webhook WARN is on an unauthenticated route. If it turns noisy in production, rate-limit it or downgrade it and rely on the metric.

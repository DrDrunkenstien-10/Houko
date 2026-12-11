# **Houko**

# **Database Design Document**

**Document Version:** 1.2  
**Schema Version:** 1.3  
**Status:** Finalized / Frozen  
**Database:** PostgreSQL  
**Authentication & User Management:** Clerk  
**Product:** Houko  
**Supported Sports:** Cricket, Football, Formula 1, Chess

---

# **1\. Introduction**

## **1.1 Purpose**

This document describes the database architecture and schema for Houko.

It serves as the technical reference for implementing the application's database, backend services, data synchronization processes and notification system.

The database design is based on the finalized Product Requirements Document (PRD).

## **1.2 Database Selection**

PostgreSQL will be used as the primary database.

Reasons for choosing PostgreSQL:

* Strong relational database capabilities.  
* JSONB support for sport-specific data.  
* Support for complex queries and relationships.  
* Transactions and concurrency management.  
* Indexing capabilities.  
* Compatibility with managed PostgreSQL hosting.  
* Support for Row Level Security.

## **1.3 Authentication and User Management**

Clerk will handle:

* User registration.  
* User login.  
* User logout.  
* Password management.  
* Forgot password and password reset.  
* User identity management.  
* Account deletion.

Houko will not store passwords or implement its own authentication system.

The application database will maintain a `profiles` table containing application-specific user information.

Clerk's user ID will be used as the primary identifier for application users.

Clerk IDs are strings, so user-related primary and foreign keys will use PostgreSQL `TEXT`.

---

# **2\. Database Design Principles**

The following principles guide the database design.

1. Use UUIDs for internally generated business entities.  
2. Use Clerk's string-based user ID for user references.  
3. Maintain a common data model for all supported sports.  
4. Store sport-specific information using JSONB where appropriate.  
5. Keep user preferences separate from sports catalogue information.  
6. Allow users to follow entire competitions.  
7. Allow users to follow teams and individuals globally.  
8. Keep event information independent of external API providers.  
9. Retain historical events and their results.  
10. Maintain only the latest standings.  
11. Store all event timestamps in UTC.  
12. Use foreign keys and database constraints to maintain data integrity.

---

# **3\. Database Schema Overview**

The database consists of 23 tables divided into seven logical modules.

| Module | Tables |
| ----- | ----- |
| User Management | profiles, user\_sports, deleted\_users |
| Sports Catalogue | sports, competitions, seasons, entities, competition\_entities |
| User Preferences | user\_competitions, user\_follows |
| Events and Results | events, event\_participants, event\_results, event\_participant\_results |
| Standings | standings, standing\_entries |
| Notifications | user\_notification\_preferences, push\_subscriptions, notification\_jobs, notification\_history |
| Data Integrations | data\_providers, external\_id\_mappings, data\_sync\_logs |

---

# **4\. User Management**

## **4.1 profiles**

Stores application-specific information about registered users.

Clerk manages authentication and user identity. This table stores only information needed by Houko.

| Column | Data Type | Constraints | Description |
| ----- | ----- | ----- | ----- |
| id | TEXT | PK | Clerk user ID |
| display\_name | VARCHAR(150) | NULL | User display name |
| timezone | VARCHAR(100) | NOT NULL | User timezone |
| created\_at | TIMESTAMPTZ | NOT NULL | Account creation |
| updated\_at | TIMESTAMPTZ | NOT NULL | Last update |
| clerk\_updated\_at | TIMESTAMPTZ | NULL | Clerk `updated_at` of the last applied user event |

Default timezone: `Asia/Kolkata`.

The profile is created or synchronized when a Clerk user is created.

Clerk webhooks can arrive out of order. A `user.created` or `user.updated` event older than `clerk_updated_at` is ignored, so a stale display name never overwrites a newer one. Events without a timestamp are applied but never move `clerk_updated_at` backwards. Added in schema version 1.3.

Name and email editing are excluded from MVP.

## **4.2 user\_sports**

Maps users to the sports they follow.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| user\_id | TEXT | FK → profiles.id |
| sport\_id | UUID | FK → sports.id |
| created\_at | TIMESTAMPTZ | NOT NULL |

Primary key: `(user_id, sport_id)`.

A user can select multiple sports.

## **4.3 deleted\_users**

Records Clerk user IDs whose deletion has been processed (a tombstone).

| Column | Data Type | Constraints | Description |
| ----- | ----- | ----- | ----- |
| user\_id | TEXT | PK | Deleted Clerk user ID |
| deleted\_at | TIMESTAMPTZ | NOT NULL | When the deletion was processed |

No foreign key to `profiles`: the profile no longer exists.

Clerk delivers webhooks at least once and not necessarily in order. Without this table, a `user.updated` or `user.created` event delivered after `user.deleted` would recreate the deleted profile. Profile creation and updates are skipped for any ID recorded here. Clerk never reuses user IDs, so the record is permanent.

The table stores only the opaque Clerk ID, with no personal data.

Added in schema version 1.2.

---

# **5\. Sports Catalogue**

## **5.1 sports**

Stores the supported sports.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| name | VARCHAR(100) | UNIQUE, NOT NULL |
| slug | VARCHAR(100) | UNIQUE, NOT NULL |
| is\_active | BOOLEAN | NOT NULL |
| created\_at | TIMESTAMPTZ | NOT NULL |

Initial records:

| Name | Slug |
| ----- | ----- |
| Cricket | cricket |
| Football | football |
| Formula 1 | formula1 |
| Chess | chess |

## **5.2 competitions**

Stores leagues, championships, tournaments and other competitions.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| sport\_id | UUID | FK → sports.id |
| name | VARCHAR(200) | NOT NULL |
| slug | VARCHAR(200) | NOT NULL |
| description | TEXT | NULL |
| is\_active | BOOLEAN | NOT NULL |
| created\_at | TIMESTAMPTZ | NOT NULL |
| updated\_at | TIMESTAMPTZ | NOT NULL |

Unique constraint: `(sport_id, slug)`.

Examples:

* Indian Premier League.  
* La Liga.  
* UEFA Champions League.  
* Formula 1 World Championship.  
* Candidates Tournament.

## **5.3 seasons**

Represents individual seasons or editions of competitions.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| competition\_id | UUID | FK → competitions.id |
| name | VARCHAR(100) | NOT NULL |
| start\_date | DATE | NULL |
| end\_date | DATE | NULL |
| is\_current | BOOLEAN | NOT NULL |
| created\_at | TIMESTAMPTZ | NOT NULL |

Unique constraint: `(competition_id, name)`.

Only one current season should exist per competition.

Examples:

* Premier League 2026/27.  
* IPL 2026\.  
* Formula 1 2026\.  
* World Chess Championship 2026\.

## **5.4 entities**

Represents teams and individual participants.

Instead of maintaining separate team and player tables, a common entity table will be used.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| sport\_id | UUID | FK → sports.id |
| name | VARCHAR(200) | NOT NULL |
| entity\_type | VARCHAR(20) | TEAM / PERSON |
| country | VARCHAR(100) | NULL |
| metadata | JSONB | NOT NULL |
| is\_active | BOOLEAN | NOT NULL |
| created\_at | TIMESTAMPTZ | NOT NULL |
| updated\_at | TIMESTAMPTZ | NOT NULL |

Examples:

| Entity | Type | Sport |
| ----- | ----- | ----- |
| India | TEAM | Cricket |
| Barcelona | TEAM | Football |
| Max Verstappen | PERSON | Formula 1 |
| Magnus Carlsen | PERSON | Chess |

The metadata field accommodates optional entity-specific information.

## **5.5 competition\_entities**

Maps teams and individuals to competitions and seasons.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| competition\_id | UUID | FK → competitions.id |
| season\_id | UUID | FK → seasons.id, NULL |
| entity\_id | UUID | FK → entities.id |
| sport\_id | UUID | FK → sports.id |
| role | VARCHAR(50) | NULL |
| created\_at | TIMESTAMPTZ | NOT NULL |

This table represents participation or association with a competition.

Membership is season-aware because teams and participants can change between seasons.

---

# **6\. User Preferences**

## **6.1 user\_competitions**

Stores competitions followed by users.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| user\_id | TEXT | FK → profiles.id |
| competition\_id | UUID | FK → competitions.id |
| created\_at | TIMESTAMPTZ | NOT NULL |

Primary key: `(user_id, competition_id)`.

Following an entire competition is supported without requiring users to follow individual teams or players.

## **6.2 user\_follows**

Stores teams and individual players followed by users.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| user\_id | TEXT | FK → profiles.id |
| entity\_id | UUID | FK → entities.id |
| created\_at | TIMESTAMPTZ | NOT NULL |

Primary key: `(user_id, entity_id)`.

### **Important design decision: Global following**

Following an entity is global, not competition-specific.

Example:

If a user follows Barcelona, they receive relevant information about Barcelona across:

* La Liga.  
* Champions League.  
* Domestic cup competitions.  
* Other supported competitions.

Following an entity does not automatically mean following every competition in which it participates.

---

# **7\. Events**

## **7.1 events**

Stores matches, races, tournament rounds, games and other sporting events.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| sport\_id | UUID | FK → sports.id |
| competition\_id | UUID | FK → competitions.id |
| season\_id | UUID | FK → seasons.id, NULL |
| parent\_event\_id | UUID | Self-referencing FK, NULL |
| name | VARCHAR(300) | NOT NULL |
| event\_type | VARCHAR(50) | NOT NULL |
| round\_number | INTEGER | NULL |
| start\_time | TIMESTAMPTZ | NULL |
| end\_time | TIMESTAMPTZ | NULL |
| status | VARCHAR(30) | NOT NULL |
| venue | VARCHAR(300) | NULL |
| sport\_data | JSONB | NOT NULL |
| last\_updated\_at | TIMESTAMPTZ | NULL |
| created\_at | TIMESTAMPTZ | NOT NULL |
| updated\_at | TIMESTAMPTZ | NOT NULL |

Supported statuses:

* SCHEDULED  
* LIVE  
* COMPLETED  
* POSTPONED  
* CANCELLED  
* ABANDONED  
* DELAYED  
* UNKNOWN

### **Event types**

Examples:

* MATCH  
* SERIES  
* RACE  
* PRACTICE  
* QUALIFYING  
* SPRINT  
* TOURNAMENT  
* ROUND  
* GAME

### **Event hierarchy**

The `parent_event_id` column allows hierarchical events.

Examples:

Formula 1:

```
Australian Grand Prix
    ├── Practice 1
    ├── Practice 2
    ├── Practice 3
    ├── Qualifying
    └── Race
```

Chess:

```
Candidates Tournament
    ├── Round 1
    │     ├── Game 1
    │     ├── Game 2
    │     └── Game 3
    ├── Round 2
    │     ├── Game 1
    │     └── Game 2
    └── Round 3
```

Sport-specific information is stored in `sport_data`.

## **7.2 event\_participants**

Connects events to participating teams or individuals.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| event\_id | UUID | FK → events.id |
| entity\_id | UUID | FK → entities.id |
| sport\_id | UUID | FK → sports.id |
| role | VARCHAR(50) | NULL |
| participant\_order | INTEGER | NULL |
| participant\_data | JSONB | NOT NULL |

Unique constraint: `(event_id, entity_id)`.

Examples:

* Football: Home team and away team.  
* Cricket: Participating teams.  
* F1: Participating drivers.  
* Chess: White and Black players.

## **7.3 event\_results**

Stores the overall result of an event.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| event\_id | UUID | PK, FK → events.id |
| winner\_entity\_id | UUID | NULL |
| result\_summary | JSONB | NOT NULL |
| result\_status | VARCHAR(50) | NULL |
| updated\_at | TIMESTAMPTZ | NOT NULL |

Examples of information stored in `result_summary`:

Cricket:

* Innings.  
* Runs.  
* Wickets.  
* Overs.  
* Match result.

Football:

* Home score.  
* Away score.  
* Half-time score.  
* Match result.

F1:

* Race winner.  
* Overall race information.

Chess:

* Game result.  
* Match or round result.

## **7.4 event\_participant\_results**

Stores individual results for participants in an event.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| event\_id | UUID | FK → event\_participants |
| entity\_id | UUID | FK → event\_participants |
| position | INTEGER | NULL |
| points | NUMERIC(12,3) | NULL |
| outcome | VARCHAR(30) | NULL |
| statistics | JSONB | NOT NULL |
| updated\_at | TIMESTAMPTZ | NOT NULL |

Unique constraint: `(event_id, entity_id)`.

The composite foreign key ensures that the result belongs to an actual event participant.

Examples:

F1:

* Driver finishing position.  
* Championship points earned.  
* Fastest lap.  
* Race status.

Chess:

* White or Black.  
* Win, loss or draw.  
* Opponent information.

Cricket:

* Individual batting and bowling statistics, if supported.

Detailed statistics are not required for the initial MVP, but the schema can accommodate them.

---

# **8\. Standings**

Historical standings will not be retained.

Only the latest standings for each competition, season and standings type will be stored.

## **8.1 standings**

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| competition\_id | UUID | FK → competitions.id |
| season\_id | UUID | FK → seasons.id, NULL |
| standings\_type | VARCHAR(50) | NOT NULL |
| last\_updated\_at | TIMESTAMPTZ | NOT NULL |

Examples of standings types:

* LEAGUE\_TABLE  
* TOURNAMENT\_POINTS  
* DRIVER\_STANDINGS  
* CONSTRUCTOR\_STANDINGS  
* CHESS\_STANDINGS

## **8.2 standing\_entries**

Stores individual rows in standings.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| standings\_id | UUID | FK → standings.id |
| entity\_id | UUID | FK → entities.id |
| position | INTEGER | NOT NULL |
| points | NUMERIC(12,3) | NULL |
| statistics | JSONB | NOT NULL |

Unique constraint: `(standings_id, entity_id)`.

The statistics field accommodates sport-specific standings information.

Examples:

Football:

* Played.  
* Won.  
* Drawn.  
* Lost.  
* Goals for.  
* Goals against.  
* Goal difference.

F1:

* Wins.  
* Podiums.  
* Championship points.

Chess:

* Wins.  
* Draws.  
* Losses.  
* Tournament points.

### **Standings update strategy**

1. Fetch the latest standings from the data provider.  
2. Validate the response.  
3. Start a database transaction.  
4. Update the standings metadata.  
5. Replace existing standing entries.  
6. Commit the transaction.

This ensures that the dashboard doesn't display partially updated standings.

---

# **9\. Notifications**

## **9.1 user\_notification\_preferences**

Stores notification preferences.

| Column | Data Type | Default |
| ----- | ----- | ----- |
| user\_id | TEXT | PK |
| push\_enabled | BOOLEAN | TRUE |
| reminder\_1h\_enabled | BOOLEAN | TRUE |
| reminder\_24h\_enabled | BOOLEAN | TRUE |
| updated\_at | TIMESTAMPTZ | NOW() |

One record per user.

## **9.2 push\_subscriptions**

Stores registered browser/device push subscriptions.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| user\_id | TEXT | FK → profiles.id |
| endpoint | TEXT | UNIQUE |
| subscription\_data | JSONB | NOT NULL |
| is\_active | BOOLEAN | NOT NULL |
| created\_at | TIMESTAMPTZ | NOT NULL |
| updated\_at | TIMESTAMPTZ | NOT NULL |

A user can register multiple devices or browsers.

## **9.3 notification\_jobs**

Stores scheduled notification jobs.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| user\_id | TEXT | FK → profiles.id |
| event\_id | UUID | FK → events.id |
| reminder\_offset\_minutes | INTEGER | 60 or 1440 |
| scheduled\_at | TIMESTAMPTZ | NOT NULL |
| status | VARCHAR(20) | NOT NULL |
| created\_at | TIMESTAMPTZ | NOT NULL |
| updated\_at | TIMESTAMPTZ | NOT NULL |

Supported statuses:

* PENDING  
* PROCESSING  
* SENT  
* CANCELLED  
* FAILED

Unique constraint:

`(user_id, event_id, reminder_offset_minutes)`.

This prevents duplicate reminders for the same user, event and reminder interval.

## **9.4 notification\_history**

Stores notification delivery history.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| user\_id | TEXT | FK → profiles.id |
| event\_id | UUID | FK → events.id |
| notification\_type | VARCHAR(50) | NOT NULL |
| delivery\_status | VARCHAR(30) | NOT NULL |
| sent\_at | TIMESTAMPTZ | NULL |
| error\_message | TEXT | NULL |
| created\_at | TIMESTAMPTZ | NOT NULL |

Used for debugging, monitoring and preventing duplicate deliveries.

---

# **10\. Data Provider Integrations**

The application will use a combination of free public APIs, open-source datasets and permitted scraping sources.

The database must remain independent of any particular provider.

## **10.1 data\_providers**

Stores external data provider information.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| name | VARCHAR(150) | UNIQUE |
| provider\_type | VARCHAR(30) | API / SCRAPER / OPEN\_DATASET |
| base\_url | TEXT | NULL |
| is\_active | BOOLEAN | NOT NULL |
| created\_at | TIMESTAMPTZ | NOT NULL |

## **10.2 external\_id\_mappings**

Maps internal records to external provider identifiers.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| provider\_id | UUID | FK → data\_providers.id |
| entity\_type | VARCHAR(30) | NOT NULL |
| internal\_id | UUID | NOT NULL |
| external\_id | VARCHAR(300) | NOT NULL |
| created\_at | TIMESTAMPTZ | NOT NULL |

Supported entity types:

* SPORT  
* COMPETITION  
* SEASON  
* ENTITY  
* EVENT

Unique constraints:

* `(provider_id, entity_type, external_id)`  
* `(provider_id, entity_type, internal_id)`

Note: `internal_id` is a polymorphic reference and is validated by the application or database-level triggers. It is not a conventional foreign key.

This table allows multiple providers to map to the same internal entity.

## **10.3 data\_sync\_logs**

Tracks synchronization operations.

| Column | Data Type | Constraints |
| ----- | ----- | ----- |
| id | UUID | PK |
| provider\_id | UUID | FK → data\_providers.id |
| operation | VARCHAR(100) | NOT NULL |
| status | VARCHAR(30) | NOT NULL |
| records\_processed | INTEGER | NOT NULL |
| error\_message | TEXT | NULL |
| started\_at | TIMESTAMPTZ | NOT NULL |
| completed\_at | TIMESTAMPTZ | NULL |

Used for tracking successful synchronizations, failures and data freshness.

---

# **11\. Entity Relationship Overview**

The major relationships are:

* One sport has multiple competitions.  
* One competition has multiple seasons.  
* One sport has multiple entities.  
* One competition has multiple participating entities.  
* One user can follow multiple sports.  
* One user can follow multiple competitions.  
* One user can follow multiple teams or players.  
* One competition can have multiple events.  
* One event can have multiple participants.  
* One event can have one overall result.  
* One event can have multiple participant results.  
* One competition can have multiple standings types.  
* One standings record can have multiple entries.  
* One user can have multiple push subscriptions.  
* One user can have multiple notification jobs.  
* One data provider can map multiple external identifiers.

The database must enforce appropriate foreign keys and uniqueness constraints for these relationships.

---

# **12\. Important Database Constraints and Indexes**

## **12.1 Primary Keys**

* Internal entities use UUID primary keys.  
* User records use Clerk's TEXT user ID.

## **12.2 Foreign Keys**

Foreign keys must be used wherever a direct relationship exists.

The polymorphic `external_id_mappings.internal_id` is the exception.

## **12.3 Sport Consistency**

The database must prevent invalid cross-sport relationships.

Examples of invalid records:

* A football event belonging to an IPL competition.  
* A cricket entity participating in a football match.

Composite foreign keys or equivalent database constraints should enforce sport consistency.

## **12.4 Season Consistency**

An event's season must belong to the same competition as the event.

Competition participation must also be season-aware.

## **12.5 Nullable Season Uniqueness**

PostgreSQL treats NULL values as distinct in ordinary unique constraints.

For standings and competition participation, use appropriate unique indexes with `COALESCE` or PostgreSQL's `NULLS NOT DISTINCT` functionality to prevent duplicate season-independent records.

## **12.6 Important Indexes**

Recommended indexes:

* `events(competition_id, start_time)`  
* `events(sport_id, status)`  
* `events(start_time, status)`  
* `events(parent_event_id)`  
* `event_participants(event_id)`  
* `event_participants(entity_id)`  
* `user_follows(entity_id)`  
* `standing_entries(standings_id, position)`  
* `notification_jobs(scheduled_at)` for pending jobs  
* `external_id_mappings(provider_id, entity_type, external_id)`  
* `data_sync_logs(provider_id, started_at)`

Additional indexes should be introduced based on actual query patterns.

---

# **13\. Clerk Integration**

Clerk is the source of truth for user identity and authentication.

PostgreSQL maintains the application-specific user profile.

## **13.1 User Registration Flow**

1. User registers through Clerk.  
2. Clerk creates the user account.  
3. Clerk sends a user-created webhook to the backend.  
4. Backend verifies the webhook signature.  
5. Backend creates a corresponding `profiles` record.  
6. Backend creates default notification preferences.  
7. User can complete sports onboarding.

## **13.2 User Update Flow**

When relevant Clerk user information changes:

1. Clerk sends a user-updated webhook.  
2. Backend verifies the webhook.  
3. Backend updates the corresponding profile fields.

Profile name and email editing remain outside the MVP user interface.

## **13.3 User Deletion Flow**

1. User requests account deletion.  
2. Application initiates deletion through Clerk.  
3. Clerk deletes the user account.  
4. Clerk sends a user-deleted webhook.  
5. Backend records the user ID in `deleted_users` and removes the corresponding profile, in one transaction.  
6. Associated user preferences, subscriptions and notification records are deleted through database cascade rules.

Deletion processing should be idempotent.

Webhooks can arrive late or out of order. The backend ignores `user.created` and `user.updated` events for any user ID in `deleted_users`, so a deleted profile is never recreated. Deletion and profile updates for the same user are serialized (a per-user transaction-level advisory lock), so a concurrent update cannot slip past the check.

Historical sports events and results must not be deleted when an individual user deletes their account.

## **13.4 Security**

* Verify Clerk webhook signatures.  
* Validate Clerk session tokens on authenticated backend requests.  
* Never trust user IDs supplied directly by the client without authentication verification.  
* Never expose secret API keys in frontend code.  
* Restrict database write access to trusted backend processes.

---

# **14\. Data Retention Policy**

| Data | Retention |
| ----- | ----- |
| User profiles | Until account deletion |
| Deleted user IDs (`deleted_users`) | Indefinitely (opaque Clerk ID only, no personal data) |
| User preferences | Until account deletion |
| Events | Indefinitely |
| Event results | Indefinitely |
| Event participants | Indefinitely |
| Standings | Latest snapshot only |
| Notification jobs | Retain according to operational cleanup policy |
| Notification history | Retain according to operational cleanup policy |
| Data synchronization logs | Retain according to operational cleanup policy |

Historical events should be preserved even after a competition season has finished.

---

# **15\. Timezone Management**

All event timestamps must be stored using PostgreSQL `TIMESTAMPTZ`.

Rules:

1. Store event timestamps in UTC.  
2. Store the user's timezone in the `profiles` table.  
3. Use the user's timezone when displaying event schedules.  
4. Schedule reminders using the event's latest known start time.  
5. Recalculate pending notifications when an event's schedule changes.

Example:

Database:

`2026-12-11T14:30:00Z`

User timezone:

`Asia/Kolkata`

Displayed time:

`11 December 2026, 8:00 PM`

---

# **16\. Sport-Specific Data Validation**

The schema has been validated against representative scenarios from all four supported sports.

| Capability | Cricket | Football | Formula 1 | Chess |
| ----- | ----- | ----- | ----- | ----- |
| Competition | Supported | Supported | Supported | Supported |
| Seasons | Supported | Supported | Supported | Supported |
| Events | Supported | Supported | Supported | Supported |
| Multiple participants | Supported | Supported | Supported | Supported |
| Overall results | Supported | Supported | Supported | Supported |
| Individual results | Supported | Supported | Supported | Supported |
| Standings | Supported | Supported | Supported | Supported |
| Hierarchical events | Supported | Supported | Supported | Supported |

### **Cricket**

* Match represented as an event.  
* Teams represented as participants.  
* Innings and scorecards stored in result JSONB.  
* Individual performances can be stored in participant results.

### **Football**

* Match represented as an event.  
* Home and away teams represented as participants.  
* Goals and match results stored in event results.  
* League tables represented using standings.

### **Formula 1**

* Grand Prix represented as a parent event.  
* Practice, qualifying, sprint and race represented as child events.  
* Drivers represented as participants.  
* Individual finishing positions and points stored in participant results.  
* Driver and constructor standings stored separately.

### **Chess**

* Tournament represented as a parent event.  
* Rounds represented as child events.  
* Individual games represented as child events of rounds.  
* Players represented as game participants.  
* Game results stored in event results.  
* Tournament standings stored using standings entries.

Detailed scorecards and advanced statistics are not mandatory for MVP.

---

# **17\. Database Security**

PostgreSQL access must be restricted according to application responsibilities.

Recommended security practices:

* Use separate database roles for application access and administration.  
* Restrict write permissions for sports catalogue and event data.  
* Protect user-specific records.  
* Validate authenticated user identity at the backend.  
* Use parameterized SQL queries or a safe ORM.  
* Enable Row Level Security if direct client-to-database access is used.  
* Do not expose database credentials or Clerk secret keys.  
* Keep external API credentials outside the database's public access layer.

The backend should own sports data synchronization and notification scheduling.

---

# **18\. Important Implementation Rules**

The following rules must be followed during development.

1. Never use external API identifiers as internal primary keys.  
2. Never delete historical events during routine synchronization.  
3. Never overwrite event history with unrelated event records.  
4. Update standings transactionally.  
5. Recalculate pending notifications when schedules change.  
6. Prevent duplicate events and notifications.  
7. Preserve the distinction between following a competition and following an entity.  
8. Treat team/player following as global.  
9. Keep provider integrations replaceable.  
10. Validate sport, competition, season and participant relationships.  
11. Use UTC for all event timestamps.  
12. Keep sport-specific fields in JSONB only when they do not need common relational querying.

---

# **19\. Final Database Inventory**

The finalized schema contains 23 tables.

| No. | Table |
| ----- | ----- |
| 1 | profiles |
| 2 | sports |
| 3 | user\_sports |
| 4 | competitions |
| 5 | seasons |
| 6 | entities |
| 7 | competition\_entities |
| 8 | user\_competitions |
| 9 | user\_follows |
| 10 | events |
| 11 | event\_participants |
| 12 | event\_results |
| 13 | event\_participant\_results |
| 14 | standings |
| 15 | standing\_entries |
| 16 | user\_notification\_preferences |
| 17 | push\_subscriptions |
| 18 | notification\_jobs |
| 19 | notification\_history |
| 20 | data\_providers |
| 21 | external\_id\_mappings |
| 22 | data\_sync\_logs |
| 23 | deleted\_users |

---

# **20\. Final Design Decisions**

| Area | Final Decision |
| ----- | ----- |
| Database | PostgreSQL |
| Authentication | Clerk |
| User ID | Clerk TEXT identifier |
| Internal IDs | UUID |
| ORM | To be decided |
| Sports data model | Common relational model |
| Sport-specific information | JSONB |
| Event hierarchy | Self-referencing events |
| Individual results | event\_participant\_results |
| Team/player following | Global |
| Competition following | Independent |
| Historical events | Retained indefinitely |
| Historical results | Retained indefinitely |
| Historical standings | Not retained |
| Latest standings | Stored |
| External providers | Provider-independent mapping |
| Event timestamps | UTC |
| User timezone | Automatically detected and stored |
| Push notifications | Supported |
| Database migrations | Version controlled |

---

# **21\. Schema Freeze**

The Houko database schema is considered frozen at version 1.3.

Change history:

* **1.1:** initial frozen schema.  
* **1.2:** added `deleted_users`, so out-of-order Clerk webhooks cannot recreate a deleted profile (a database integrity issue).  
* **1.3:** added `profiles.clerk_updated_at`, so an out-of-order Clerk webhook cannot overwrite newer profile data with older data (a database integrity issue).

Any subsequent structural changes must be introduced through versioned database migrations.

The schema will only be revised if:

* An actual sports data provider cannot be mapped correctly.  
* A real-world use case reveals a missing relationship.  
* A database integrity issue is discovered.  
* An approved product requirement requires a structural change.

Future enhancements should not result in unnecessary changes to the existing data model.

## **Conclusion**

The database is designed to provide a common foundation for Cricket, Football, Formula 1 and Chess while keeping sport-specific data flexible.

It separates user preferences, sports catalogue information, events, results, standings, notifications and external data integrations.

The design supports the finalized MVP requirements and leaves room for future sports and capabilities without requiring a complete database redesign.

**Houko — Database Schema v1.3: Frozen.**


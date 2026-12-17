-- One row per user, all on by default (DB design §9.1). New profiles get theirs
-- when Clerk's webhook creates them; this backfills the existing ones.
CREATE TABLE user_notification_preferences (
    user_id              TEXT PRIMARY KEY REFERENCES profiles (id) ON DELETE CASCADE,
    push_enabled         BOOLEAN     NOT NULL DEFAULT TRUE,
    reminder_1h_enabled  BOOLEAN     NOT NULL DEFAULT TRUE,
    reminder_24h_enabled BOOLEAN     NOT NULL DEFAULT TRUE,
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO user_notification_preferences (user_id) SELECT id FROM profiles;

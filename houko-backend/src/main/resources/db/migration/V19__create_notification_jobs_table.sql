-- One reminder per user, event and offset (DB design §9.3); the unique
-- constraint is what prevents duplicates. Events are never deleted, so only
-- the user's deletion cascades.
CREATE TABLE notification_jobs (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 TEXT        NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,
    event_id                UUID        NOT NULL REFERENCES events (id),
    reminder_offset_minutes INTEGER     NOT NULL CHECK (reminder_offset_minutes IN (60, 1440)),
    scheduled_at            TIMESTAMPTZ NOT NULL,
    status                  VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                            CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'CANCELLED', 'FAILED')),
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, event_id, reminder_offset_minutes)
);

CREATE INDEX notification_jobs_pending_scheduled_at_idx ON notification_jobs (scheduled_at) WHERE status = 'PENDING';
-- Finds jobs stuck after a crash.
CREATE INDEX notification_jobs_processing_updated_at_idx ON notification_jobs (updated_at) WHERE status = 'PROCESSING';

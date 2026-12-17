-- The final outcome of each reminder (DB design §9.4), for debugging and monitoring.
CREATE TABLE notification_history (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id           TEXT        NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,
    event_id          UUID        NOT NULL REFERENCES events (id),
    notification_type VARCHAR(50) NOT NULL,
    delivery_status   VARCHAR(30) NOT NULL,
    sent_at           TIMESTAMPTZ,
    error_message     TEXT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX notification_history_user_id_idx ON notification_history (user_id);

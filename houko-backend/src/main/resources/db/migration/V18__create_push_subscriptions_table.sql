-- Browsers and devices that receive a user's push notifications (DB design
-- §9.2). An endpoint identifies one browser, so it belongs to one user at a
-- time. subscription_data holds the browser's encryption keys.
CREATE TABLE push_subscriptions (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id           TEXT        NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,
    endpoint          TEXT        NOT NULL UNIQUE,
    subscription_data JSONB       NOT NULL,
    is_active         BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX push_subscriptions_user_id_idx ON push_subscriptions (user_id);

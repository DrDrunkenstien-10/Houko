-- Teams and individual participants of every sport (DB design §5.4).
CREATE TABLE entities (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sport_id    UUID         NOT NULL REFERENCES sports (id),
    name        VARCHAR(200) NOT NULL,
    entity_type VARCHAR(20)  NOT NULL CHECK (entity_type IN ('TEAM', 'PERSON')),
    country     VARCHAR(100),
    metadata    JSONB        NOT NULL DEFAULT '{}',
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    -- Target of composite foreign keys that keep links within one sport.
    UNIQUE (id, sport_id)
);

-- Leagues, championships and tournaments (DB design §5.2). Slugs are unique
-- only within a sport, so API clients address competitions by id.
CREATE TABLE competitions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sport_id    UUID         NOT NULL REFERENCES sports (id),
    name        VARCHAR(200) NOT NULL,
    slug        VARCHAR(200) NOT NULL,
    description TEXT,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (sport_id, slug)
);

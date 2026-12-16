-- Seasons or editions of a competition (DB design §5.3).
CREATE TABLE seasons (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    competition_id UUID         NOT NULL REFERENCES competitions (id),
    name           VARCHAR(100) NOT NULL,
    start_date     DATE,
    end_date       DATE,
    is_current     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (competition_id, name),
    -- Target of composite foreign keys that keep a season within its competition.
    UNIQUE (id, competition_id)
);

-- Only one current season per competition.
CREATE UNIQUE INDEX seasons_one_current_per_competition ON seasons (competition_id) WHERE is_current;

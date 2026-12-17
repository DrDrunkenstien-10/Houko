-- Matches, races, rounds, games and other sporting events (DB design §7.1).
-- Composite foreign keys block a competition from another sport (§12.3), a
-- season from another competition (§12.4) and a parent from another competition.
CREATE TABLE events (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sport_id        UUID         NOT NULL REFERENCES sports (id),
    competition_id  UUID         NOT NULL,
    season_id       UUID,
    parent_event_id UUID,
    name            VARCHAR(300) NOT NULL,
    event_type      VARCHAR(50)  NOT NULL,
    round_number    INTEGER,
    start_time      TIMESTAMPTZ,
    end_time        TIMESTAMPTZ,
    status          VARCHAR(30)  NOT NULL CHECK (status IN ('SCHEDULED', 'LIVE', 'COMPLETED', 'POSTPONED',
                                                            'CANCELLED', 'ABANDONED', 'DELAYED', 'UNKNOWN')),
    venue           VARCHAR(300),
    sport_data      JSONB        NOT NULL DEFAULT '{}',
    last_updated_at TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    -- Targets of composite foreign keys.
    UNIQUE (id, sport_id),
    UNIQUE (id, competition_id),
    FOREIGN KEY (competition_id, sport_id) REFERENCES competitions (id, sport_id),
    -- Not checked while season_id or parent_event_id is NULL.
    FOREIGN KEY (season_id, competition_id) REFERENCES seasons (id, competition_id),
    FOREIGN KEY (parent_event_id, competition_id) REFERENCES events (id, competition_id)
);

CREATE INDEX events_competition_id_start_time_idx ON events (competition_id, start_time);
CREATE INDEX events_sport_id_status_idx ON events (sport_id, status);
CREATE INDEX events_start_time_status_idx ON events (start_time, status);
CREATE INDEX events_parent_event_id_idx ON events (parent_event_id);

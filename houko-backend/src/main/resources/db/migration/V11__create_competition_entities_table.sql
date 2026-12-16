-- Which teams and participants take part in which competition and season
-- (DB design §5.5). Composite foreign keys block cross-sport links (§12.3) and
-- a season from another competition (§12.4).
ALTER TABLE competitions ADD CONSTRAINT competitions_id_sport_id_key UNIQUE (id, sport_id);

CREATE TABLE competition_entities (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    competition_id UUID        NOT NULL,
    season_id      UUID,
    entity_id      UUID        NOT NULL,
    sport_id       UUID        NOT NULL REFERENCES sports (id),
    role           VARCHAR(50),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    FOREIGN KEY (competition_id, sport_id) REFERENCES competitions (id, sport_id),
    FOREIGN KEY (entity_id, sport_id) REFERENCES entities (id, sport_id),
    -- Not checked while season_id is NULL (a season-independent membership).
    FOREIGN KEY (season_id, competition_id) REFERENCES seasons (id, competition_id),
    -- One membership per competition, season and entity, counting NULL seasons as equal (§12.5).
    UNIQUE NULLS NOT DISTINCT (competition_id, season_id, entity_id)
);

CREATE INDEX competition_entities_entity_id_idx ON competition_entities (entity_id);

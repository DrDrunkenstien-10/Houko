-- Teams and individuals taking part in an event (DB design §7.2). Composite
-- foreign keys block a participant from another sport (§12.3). The unique
-- constraint also serves lookups by event.
CREATE TABLE event_participants (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id          UUID  NOT NULL,
    entity_id         UUID  NOT NULL,
    sport_id          UUID  NOT NULL REFERENCES sports (id),
    role              VARCHAR(50),
    participant_order INTEGER,
    participant_data  JSONB NOT NULL DEFAULT '{}',
    UNIQUE (event_id, entity_id),
    FOREIGN KEY (event_id, sport_id) REFERENCES events (id, sport_id),
    FOREIGN KEY (entity_id, sport_id) REFERENCES entities (id, sport_id)
);

CREATE INDEX event_participants_entity_id_idx ON event_participants (entity_id);

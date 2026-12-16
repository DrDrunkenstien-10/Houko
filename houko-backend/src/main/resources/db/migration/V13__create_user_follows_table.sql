-- Teams and players each user follows (DB design §6.2). Following is global:
-- it covers the entity in every competition. Deleting a user removes their
-- follows; an entity that users follow can't be deleted.
CREATE TABLE user_follows (
    user_id    TEXT        NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,
    entity_id  UUID        NOT NULL REFERENCES entities (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, entity_id)
);

-- Finds an entity's followers, e.g. for reminders (§12.6).
CREATE INDEX user_follows_entity_id_idx ON user_follows (entity_id);

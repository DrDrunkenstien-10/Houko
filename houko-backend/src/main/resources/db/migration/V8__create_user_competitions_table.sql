-- Competitions each user follows (DB design §6.1). Deleting a user removes
-- their selections; a competition that users follow can't be deleted.
CREATE TABLE user_competitions (
    user_id        TEXT        NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,
    competition_id UUID        NOT NULL REFERENCES competitions (id),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, competition_id)
);

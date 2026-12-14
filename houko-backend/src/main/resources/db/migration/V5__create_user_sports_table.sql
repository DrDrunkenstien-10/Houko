-- Sports each user follows (DB design §4.2). Deleting a user removes their
-- selections; a sport that users have selected can't be deleted.
CREATE TABLE user_sports (
    user_id    TEXT        NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,
    sport_id   UUID        NOT NULL REFERENCES sports (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, sport_id)
);

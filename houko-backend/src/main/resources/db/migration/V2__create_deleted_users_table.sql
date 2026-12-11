-- Clerk user IDs whose user.deleted webhook has been processed. Clerk never
-- reuses IDs, so a late user.created / user.updated for one of them is ignored
-- instead of recreating the profile. Holds no personal data.
CREATE TABLE deleted_users (
    user_id    TEXT PRIMARY KEY,
    deleted_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

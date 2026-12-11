-- Clerk's updated_at for the user event last applied to this profile. Webhooks
-- can arrive out of order; an event older than this is ignored so a stale
-- display name can't overwrite a newer one. NULL until the first event with a
-- timestamp is applied.
ALTER TABLE profiles ADD COLUMN clerk_updated_at TIMESTAMPTZ;

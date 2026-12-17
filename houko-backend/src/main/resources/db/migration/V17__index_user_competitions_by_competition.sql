-- Finds a competition's followers for reminders; the primary key leads with user_id.
CREATE INDEX user_competitions_competition_id_idx ON user_competitions (competition_id);

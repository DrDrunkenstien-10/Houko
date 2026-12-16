-- Illustrative current seasons, teams and players for the seeded competitions,
-- until a sports data provider supplies them. Provider sync maps onto these
-- rows through external_id_mappings. Season dates are left unknown.

INSERT INTO seasons (competition_id, name, is_current)
SELECT c.id, v.name, TRUE
FROM (VALUES
    ('ipl', 'IPL 2026'),
    ('icc-cricket-world-cup', 'ICC Cricket World Cup 2027'),
    ('premier-league', 'Premier League 2026/27'),
    ('la-liga', 'La Liga 2026/27'),
    ('uefa-champions-league', 'UEFA Champions League 2026/27'),
    ('f1-world-championship', 'Formula 1 2026'),
    ('world-chess-championship', 'World Chess Championship 2026'),
    ('candidates-tournament', 'Candidates Tournament 2026')
) AS v (competition_slug, name)
JOIN competitions c ON c.slug = v.competition_slug;

INSERT INTO entities (sport_id, name, entity_type, country)
SELECT s.id, v.name, v.entity_type, v.country
FROM (VALUES
    ('cricket', 'India', 'TEAM', 'India'),
    ('cricket', 'Australia', 'TEAM', 'Australia'),
    ('cricket', 'England', 'TEAM', 'England'),
    ('cricket', 'South Africa', 'TEAM', 'South Africa'),
    ('cricket', 'New Zealand', 'TEAM', 'New Zealand'),
    ('cricket', 'Mumbai Indians', 'TEAM', 'India'),
    ('cricket', 'Royal Challengers Bengaluru', 'TEAM', 'India'),
    ('cricket', 'Chennai Super Kings', 'TEAM', 'India'),
    ('cricket', 'Kolkata Knight Riders', 'TEAM', 'India'),
    ('cricket', 'Gujarat Titans', 'TEAM', 'India'),
    ('football', 'Manchester City', 'TEAM', 'England'),
    ('football', 'Arsenal', 'TEAM', 'England'),
    ('football', 'Liverpool', 'TEAM', 'England'),
    ('football', 'Chelsea', 'TEAM', 'England'),
    ('football', 'Barcelona', 'TEAM', 'Spain'),
    ('football', 'Real Madrid', 'TEAM', 'Spain'),
    ('football', 'Atlético Madrid', 'TEAM', 'Spain'),
    ('football', 'Athletic Club', 'TEAM', 'Spain'),
    ('football', 'Bayern Munich', 'TEAM', 'Germany'),
    ('formula1', 'Max Verstappen', 'PERSON', 'Netherlands'),
    ('formula1', 'Lewis Hamilton', 'PERSON', 'United Kingdom'),
    ('formula1', 'Charles Leclerc', 'PERSON', 'Monaco'),
    ('formula1', 'Lando Norris', 'PERSON', 'United Kingdom'),
    ('formula1', 'Oscar Piastri', 'PERSON', 'Australia'),
    ('formula1', 'George Russell', 'PERSON', 'United Kingdom'),
    ('chess', 'Gukesh Dommaraju', 'PERSON', 'India'),
    ('chess', 'Fabiano Caruana', 'PERSON', 'United States'),
    ('chess', 'Hikaru Nakamura', 'PERSON', 'United States'),
    ('chess', 'R Praggnanandhaa', 'PERSON', 'India'),
    ('chess', 'Anish Giri', 'PERSON', 'Netherlands'),
    ('chess', 'Wei Yi', 'PERSON', 'China')
) AS v (sport_slug, name, entity_type, country)
JOIN sports s ON s.slug = v.sport_slug;

-- Memberships in each competition's current season. Entity names are unique
-- within a sport in this seed.
INSERT INTO competition_entities (competition_id, season_id, entity_id, sport_id)
SELECT c.id, se.id, e.id, c.sport_id
FROM (VALUES
    ('icc-cricket-world-cup', 'India'),
    ('icc-cricket-world-cup', 'Australia'),
    ('icc-cricket-world-cup', 'England'),
    ('icc-cricket-world-cup', 'South Africa'),
    ('icc-cricket-world-cup', 'New Zealand'),
    ('ipl', 'Mumbai Indians'),
    ('ipl', 'Royal Challengers Bengaluru'),
    ('ipl', 'Chennai Super Kings'),
    ('ipl', 'Kolkata Knight Riders'),
    ('ipl', 'Gujarat Titans'),
    ('premier-league', 'Manchester City'),
    ('premier-league', 'Arsenal'),
    ('premier-league', 'Liverpool'),
    ('premier-league', 'Chelsea'),
    ('la-liga', 'Barcelona'),
    ('la-liga', 'Real Madrid'),
    ('la-liga', 'Atlético Madrid'),
    ('la-liga', 'Athletic Club'),
    ('uefa-champions-league', 'Barcelona'),
    ('uefa-champions-league', 'Real Madrid'),
    ('uefa-champions-league', 'Manchester City'),
    ('uefa-champions-league', 'Arsenal'),
    ('uefa-champions-league', 'Liverpool'),
    ('uefa-champions-league', 'Bayern Munich'),
    ('f1-world-championship', 'Max Verstappen'),
    ('f1-world-championship', 'Lewis Hamilton'),
    ('f1-world-championship', 'Charles Leclerc'),
    ('f1-world-championship', 'Lando Norris'),
    ('f1-world-championship', 'Oscar Piastri'),
    ('f1-world-championship', 'George Russell'),
    ('world-chess-championship', 'Gukesh Dommaraju'),
    ('candidates-tournament', 'Fabiano Caruana'),
    ('candidates-tournament', 'Hikaru Nakamura'),
    ('candidates-tournament', 'R Praggnanandhaa'),
    ('candidates-tournament', 'Anish Giri'),
    ('candidates-tournament', 'Wei Yi')
) AS v (competition_slug, entity_name)
JOIN competitions c ON c.slug = v.competition_slug
JOIN seasons se ON se.competition_id = c.id AND se.is_current
JOIN entities e ON e.sport_id = c.sport_id AND e.name = v.entity_name;

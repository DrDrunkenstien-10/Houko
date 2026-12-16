-- The initial competitions (PRD §3.3), until a sports data provider supplies
-- them. Provider sync maps onto these rows through external_id_mappings.
INSERT INTO competitions (sport_id, name, slug)
SELECT s.id, c.name, c.slug
FROM (VALUES
    ('cricket', 'Indian Premier League', 'ipl'),
    ('cricket', 'ICC Cricket World Cup', 'icc-cricket-world-cup'),
    ('football', 'Premier League', 'premier-league'),
    ('football', 'La Liga', 'la-liga'),
    ('football', 'UEFA Champions League', 'uefa-champions-league'),
    ('formula1', 'Formula 1 World Championship', 'f1-world-championship'),
    ('chess', 'World Chess Championship', 'world-chess-championship'),
    ('chess', 'Candidates Tournament', 'candidates-tournament')
) AS c (sport_slug, name, slug)
JOIN sports s ON s.slug = c.sport_slug;

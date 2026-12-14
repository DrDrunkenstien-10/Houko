-- The supported sports (DB design §5.1). Users select them by slug, which is
-- stable across environments; the UUIDs differ per database.
CREATE TABLE sports (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name       VARCHAR(100) NOT NULL UNIQUE,
    slug       VARCHAR(100) NOT NULL UNIQUE,
    is_active  BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

INSERT INTO sports (name, slug) VALUES
    ('Cricket', 'cricket'),
    ('Football', 'football'),
    ('Formula 1', 'formula1'),
    ('Chess', 'chess');

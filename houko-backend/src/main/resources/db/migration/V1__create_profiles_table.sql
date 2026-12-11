CREATE TABLE profiles (
    id           TEXT PRIMARY KEY,
    display_name VARCHAR(150),
    timezone     VARCHAR(100) NOT NULL DEFAULT 'Asia/Kolkata',
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

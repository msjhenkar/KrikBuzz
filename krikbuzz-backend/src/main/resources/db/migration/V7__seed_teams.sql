INSERT INTO teams (name, short_name) VALUES
    ('England', 'ENG'),
    ('New Zealand', 'NZ'),
    ('South Africa', 'SA'),
    ('Pakistan', 'PAK'),
    ('Sri Lanka', 'SL')
ON CONFLICT (upper(short_name)) DO NOTHING;

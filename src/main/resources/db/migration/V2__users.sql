-- V2: fans and the admin. Signup always creates a FAN; the only ADMIN is seeded here.
CREATE TABLE users (
    id            bigserial   PRIMARY KEY,
    email         text        NOT NULL,
    password_hash text        NOT NULL,
    name          text        NOT NULL,
    role          text        NOT NULL CHECK (role IN ('FAN', 'ADMIN')),
    created_at    timestamptz NOT NULL DEFAULT now()
);

-- Emails are unique ignoring case: Ankit@x.com and ankit@x.com are the same account.
CREATE UNIQUE INDEX uq_users_email_lower ON users (lower(email));

-- Test logins (listed in the README): BCrypt cost 10, passwords never stored in plain text.
INSERT INTO users (email, password_hash, name, role) VALUES
    ('admin@krikbuzz.test', '$2b$10$wF4Avm6jEKyMu2wzlTlFh.sLXFJzLGJJ/e5DFUAcUBPBuahS6iBt.', 'Krikbuzz Admin', 'ADMIN'),
    ('fan@krikbuzz.test',   '$2b$10$NrrbsG4AkMRcFCu4kGuSk.K42pfHLhx3SXhGhTa7xuWSDitnVSRu2', 'Test Fan',       'FAN');

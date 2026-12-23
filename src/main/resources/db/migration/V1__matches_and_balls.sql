-- V1: the demo match and every delivery bowled in it.
CREATE TABLE matches (
    id                   text        PRIMARY KEY,
    title                text        NOT NULL,
    team_a               text        NOT NULL,
    team_b               text        NOT NULL,
    last_seq             bigint      NOT NULL DEFAULT 0,
    cycle                int         NOT NULL DEFAULT 1,
    cycle_start_seq      bigint      NOT NULL DEFAULT 1,
    prev_cycle_start_seq bigint      NULL,
    created_at           timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE balls (
    id                bigserial   PRIMARY KEY,
    match_id          text        NOT NULL REFERENCES matches (id),
    seq               bigint      NOT NULL,
    cycle             int         NOT NULL,
    innings           smallint    NOT NULL,
    over_no           smallint    NOT NULL,
    ball_in_over      smallint    NOT NULL,
    legal             boolean     NOT NULL,
    batter            text        NOT NULL,
    bowler            text        NOT NULL,
    runs_bat          smallint    NOT NULL,
    extras            smallint    NOT NULL,
    extra_type        text        NULL CHECK (extra_type IN ('WIDE', 'NO_BALL')),
    wicket            boolean     NOT NULL,
    wicket_kind       text        NULL,
    team_runs         int         NOT NULL,
    team_wickets      smallint    NOT NULL,
    legal_balls       smallint    NOT NULL,
    target            int         NULL,
    commentary        text        NULL,
    commentary_source text        NULL CHECK (commentary_source IN ('AI', 'TEMPLATE')),
    created_at        timestamptz NOT NULL DEFAULT now(),
    -- One row per seq per match: the database itself refuses a duplicate or reused seq.
    CONSTRAINT uq_balls_match_seq UNIQUE (match_id, seq)
);

CREATE INDEX idx_balls_match_cycle_innings_over ON balls (match_id, cycle, innings, over_no);

INSERT INTO matches (id, title, team_a, team_b)
VALUES ('demo', 'Krikbuzz Demo: Mumbai Mavericks vs Delhi Dynamos', 'Mumbai Mavericks', 'Delhi Dynamos');

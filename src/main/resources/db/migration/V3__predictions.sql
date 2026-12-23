-- V3: a fan's guess of an over's runs. One per fan per over (the UNIQUE constraint), scored when the over ends.
CREATE TABLE predictions (
    id         bigserial   PRIMARY KEY,
    user_id    bigint      NOT NULL REFERENCES users (id),
    match_id   text        NOT NULL REFERENCES matches (id),
    cycle      int         NOT NULL,
    innings    smallint    NOT NULL,
    over_no    smallint    NOT NULL,
    bucket     text        NOT NULL CHECK (bucket IN ('0-5', '6-10', '11+')),
    points     smallint    NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_predictions_one_per_over UNIQUE (user_id, match_id, cycle, innings, over_no)
);

CREATE INDEX idx_predictions_over ON predictions (match_id, cycle, innings, over_no);

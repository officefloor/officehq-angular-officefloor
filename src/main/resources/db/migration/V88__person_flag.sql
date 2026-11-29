-- A person's flag, set by a steward: a reason and an until-date (inclusive). While the sheet's today
-- is on or before the until-date, only a steward may open a claim of the person; after it the flag
-- has no effect. A new flag replaces the person's last one.
CREATE TABLE person_flag (
    sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id  BIGINT       NOT NULL REFERENCES person (id),
    reason     VARCHAR(500) NOT NULL,
    until_date DATE         NOT NULL,
    set_by     VARCHAR(200) NOT NULL,
    set_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (sheet_id, person_id)
);

-- The last rollover of each sheet, kept so a steward can undo it on the same sheet-today: who made it, on which
-- sheet-today, the old fiscal year it rolled over, and the periods it generated (names, comma separated). Replaced by
-- the next rollover; removed when undone.
CREATE TABLE rollover_last (
    sheet_id VARCHAR(200) PRIMARY KEY REFERENCES sheet (id),
    made_by VARCHAR(200) NOT NULL,
    made_on DATE NOT NULL,
    fy VARCHAR(20) NOT NULL,
    periods VARCHAR(4000) NOT NULL DEFAULT ''
);
-- The opening amounts the last rollover added, taken back when it is undone.
CREATE TABLE rollover_last_opening (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    period_name VARCHAR(200) NOT NULL,
    person_id BIGINT NOT NULL REFERENCES person (id),
    amount DECIMAL(19, 2) NOT NULL,
    PRIMARY KEY (sheet_id, period_name, person_id)
);

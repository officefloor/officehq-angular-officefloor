-- The last rollover of a sheet, kept so it can be undone: who made it, on which sheet-today, and the old fiscal
-- year. One per sheet (a later rollover replaces it; undoing it removes it).
CREATE TABLE rollover (
    sheet_id VARCHAR(200) NOT NULL PRIMARY KEY REFERENCES sheet (id),
    by_user VARCHAR(200) NOT NULL,
    made_on DATE NOT NULL,
    fy INT NOT NULL
);
-- The periods the sheet's last rollover generated.
CREATE TABLE rollover_period (
    sheet_id VARCHAR(200) NOT NULL REFERENCES rollover (sheet_id) ON DELETE CASCADE,
    period_id BIGINT NOT NULL REFERENCES period (id) ON DELETE CASCADE,
    PRIMARY KEY (sheet_id, period_id)
);
-- The opening balances the sheet's last rollover added: the amount added for a person in a period.
CREATE TABLE rollover_opening (
    sheet_id VARCHAR(200) NOT NULL REFERENCES rollover (sheet_id) ON DELETE CASCADE,
    period_id BIGINT NOT NULL REFERENCES period (id) ON DELETE CASCADE,
    person_id BIGINT NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    amount DECIMAL(19, 2) NOT NULL,
    PRIMARY KEY (sheet_id, period_id, person_id)
);

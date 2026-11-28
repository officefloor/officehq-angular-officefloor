-- Each sheet's last rollover, so it can be undone on the sheet-today it was made by whoever made it:
-- the fiscal year rolled over, who and on which sheet-today, the periods it generated and the opening
-- balances it added. Replaced by the next rollover; removed when undone.
CREATE TABLE rollover_log (
    sheet_id    VARCHAR(200) NOT NULL PRIMARY KEY REFERENCES sheet (id) ON DELETE CASCADE,
    fiscal_year INT          NOT NULL,
    made_by     VARCHAR(200) NOT NULL,
    made_on     DATE         NOT NULL,
    -- Whether this rollover was the one that rolled its year over (and carried its open figures).
    carried     BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE TABLE rollover_log_period (
    sheet_id    VARCHAR(200) NOT NULL REFERENCES rollover_log (sheet_id) ON DELETE CASCADE,
    period_name VARCHAR(200) NOT NULL,
    PRIMARY KEY (sheet_id, period_name)
);
CREATE TABLE rollover_log_opening (
    sheet_id    VARCHAR(200)   NOT NULL REFERENCES rollover_log (sheet_id) ON DELETE CASCADE,
    period_name VARCHAR(200)   NOT NULL,
    person_id   BIGINT         NOT NULL,
    amount      DECIMAL(14, 2) NOT NULL,
    PRIMARY KEY (sheet_id, period_name, person_id)
);
-- The fiscal years of a sheet that have been rolled over: their open figures were carried into the next
-- year's openings, so rolling the same year over again carries nothing more, and monthly generation
-- makes no new period inside them. Removed when the rollover that rolled the year over is undone.
CREATE TABLE rolled_over_year (
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    fiscal_year INT          NOT NULL,
    PRIMARY KEY (sheet_id, fiscal_year)
);

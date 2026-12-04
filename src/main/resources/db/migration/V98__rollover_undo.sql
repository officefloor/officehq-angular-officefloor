-- The last rollover made on each sheet, so it can be undone on the same sheet-today by whoever made it:
-- who made it, the sheet's today when made, the fiscal year rolled over, the periods it generated and
-- the opening amounts it added (created: whether the opening row did not exist before).
CREATE TABLE last_rollover (
    sheet_id VARCHAR(200) NOT NULL PRIMARY KEY,
    made_by  VARCHAR(200) NOT NULL,
    made_on  DATE         NOT NULL,
    fy       INT          NOT NULL
);
CREATE TABLE last_rollover_period (
    sheet_id    VARCHAR(200) NOT NULL,
    period_name VARCHAR(200) NOT NULL,
    PRIMARY KEY (sheet_id, period_name)
);
CREATE TABLE last_rollover_opening (
    sheet_id    VARCHAR(200)   NOT NULL,
    period_name VARCHAR(200)   NOT NULL,
    person_id   BIGINT         NOT NULL,
    amount      DECIMAL(19, 2) NOT NULL,
    created     BOOLEAN        NOT NULL,
    PRIMARY KEY (sheet_id, period_name, person_id)
);

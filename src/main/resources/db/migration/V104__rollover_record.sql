-- Each year end rollover on a sheet, so the last one can be undone on the sheet-today it was made by the
-- steward who made it: the old fiscal year's name, the ids of the periods it generated (comma separated) and
-- the opening balances it set ("<period id>:<person id>=<amount>", comma separated). Undone once taken back.
CREATE TABLE rollover (
    id          BIGINT        AUTO_INCREMENT PRIMARY KEY,
    sheet_id    VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    fy          VARCHAR(20)   NOT NULL,
    made_by     VARCHAR(200)  NOT NULL,
    made_on     DATE          NOT NULL,
    period_ids  VARCHAR(4000) NOT NULL,
    openings    VARCHAR(4000) NOT NULL,
    undone      BOOLEAN       NOT NULL DEFAULT FALSE
);
CREATE INDEX rollover_sheet ON rollover (sheet_id, id);

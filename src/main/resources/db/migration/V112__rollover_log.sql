-- Each year-end rollover made on a sheet, so the last one can be undone on the same sheet-today by the steward who
-- made it: the periods it generated (names, comma-separated), the period its opening balances went to and each
-- balance it set (person id:amount, semicolon-separated). undone marks a rollover taken back.
CREATE TABLE rollover_log (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id       VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    made_by        VARCHAR(200)  NOT NULL,
    made_on        DATE          NOT NULL,
    fy             VARCHAR(20)   NOT NULL,
    periods        VARCHAR(4000) NOT NULL,
    opening_period VARCHAR(500),
    openings       VARCHAR(8000) NOT NULL,
    undone         BOOLEAN       DEFAULT FALSE NOT NULL
);
CREATE INDEX rollover_log_sheet ON rollover_log (sheet_id);

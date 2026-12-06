-- Each rollover made on a sheet: who made it, on which sheet-today, for which old fiscal year, the ids of the periods
-- it generated and of the opening rows it set (comma-separated), and whether it has been undone.
CREATE TABLE rollover (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id    VARCHAR(200)  NOT NULL,
    user_name   VARCHAR(200)  NOT NULL,
    made_on     DATE          NOT NULL,
    fy          INT           NOT NULL,
    period_ids  VARCHAR(4000) NOT NULL,
    opening_ids VARCHAR(4000) NOT NULL,
    undone      BOOLEAN       NOT NULL DEFAULT FALSE
);
CREATE INDEX rollover_sheet ON rollover (sheet_id, id);

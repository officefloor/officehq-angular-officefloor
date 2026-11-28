-- A plan's pauses: paused on a day and resumed on a later (or the same) day, or not yet resumed (NULL).
-- A plan date on or after the day paused and before the day resumed is skipped: no claim is made for it.
CREATE TABLE plan_pause (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    plan_id     BIGINT       NOT NULL REFERENCES plan (id) ON DELETE CASCADE,
    paused_on   DATE         NOT NULL,
    resumed_on  DATE         NULL
);

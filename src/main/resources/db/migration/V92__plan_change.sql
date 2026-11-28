-- A plan's amount changes, in the order made: the sheet's today when changed and the new amount (two
-- decimals). The plan's amount column holds the latest; claims already generated keep their amounts.
CREATE TABLE plan_change (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id    VARCHAR(200)   NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    plan_id     BIGINT         NOT NULL REFERENCES plan (id) ON DELETE CASCADE,
    changed_on  DATE           NOT NULL,
    amount      DECIMAL(14, 2) NOT NULL
);

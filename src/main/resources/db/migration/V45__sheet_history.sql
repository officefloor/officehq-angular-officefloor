-- The sheet's state as it stood at the end of a day: written when the sheet's today moves off held_on,
-- holding everything that figures use (the sheet and its settings, rates, people and claims) as JSON.
-- A statement taken as of a date reads the last one held on or before it.
CREATE TABLE sheet_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    held_on DATE NOT NULL,
    state CLOB NOT NULL
);
CREATE INDEX sheet_history_sheet ON sheet_history(sheet_id, held_on);

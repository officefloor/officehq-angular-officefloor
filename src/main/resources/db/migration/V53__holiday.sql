-- Holidays of a sheet: dates, each at most once per sheet. A claim's due-by fixed at its creation is moved past
-- the holidays on the sheet then (to the next day that is not one); a holiday added later leaves due-bys as they are.
CREATE TABLE holiday (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    holiday_date DATE NOT NULL,
    CONSTRAINT holiday_date UNIQUE (sheet_id, holiday_date)
);

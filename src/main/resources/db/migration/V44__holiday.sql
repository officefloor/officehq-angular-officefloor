-- A sheet's holidays: a claim's due-by, fixed when it is created, that falls on one moves to the next day that is not one.
CREATE TABLE holiday (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id     VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    holiday_date DATE NOT NULL,
    CONSTRAINT holiday_unique UNIQUE (sheet_id, holiday_date)
);

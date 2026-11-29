-- The holidays on a sheet: each date at most once. A claim's due-by, fixed when it is created, is
-- moved past the holidays on the sheet then. added_on is the sheet's today when it was added.
CREATE TABLE holiday (
    sheet_id     VARCHAR(200) NOT NULL REFERENCES sheet (id),
    holiday_date DATE         NOT NULL,
    added_by     VARCHAR(200) NOT NULL,
    added_on     DATE         NOT NULL,
    PRIMARY KEY (sheet_id, holiday_date)
);

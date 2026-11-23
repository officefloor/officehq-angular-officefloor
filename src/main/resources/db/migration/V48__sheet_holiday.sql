-- The sheet's holidays: a claim's due-by, fixed when the claim is created, is moved past any of them.
CREATE TABLE sheet_holiday (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    holiday DATE NOT NULL,
    PRIMARY KEY (sheet_id, holiday)
);

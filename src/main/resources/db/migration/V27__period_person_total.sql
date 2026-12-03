-- Closing a period also fixes each person's due-total for it (the due of their counted claims dated
-- in it, two decimals), for every person on the sheet at that moment. Reopening removes them. A
-- person with no row here for a closed period shows 0.00 for it.
CREATE TABLE period_person_total (
    sheet_id    VARCHAR(200)   NOT NULL,
    period_name VARCHAR(200)   NOT NULL,
    person_id   BIGINT         NOT NULL,
    total       DECIMAL(19, 2) NOT NULL,
    PRIMARY KEY (sheet_id, period_name, person_id)
);

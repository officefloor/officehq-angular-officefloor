-- Each person's due-total for a closed period, fixed when it was closed (for everyone on the sheet
-- then). Dropped when the period is reopened, so the figures are live again.
CREATE TABLE period_person_total (
    period_id  BIGINT         NOT NULL REFERENCES period (id),
    person_id  BIGINT         NOT NULL,
    total      DECIMAL(15, 2) NOT NULL,
    PRIMARY KEY (period_id, person_id)
);

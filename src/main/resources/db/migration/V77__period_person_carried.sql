-- Each person's carried figure for a closed (or soft-closed) period, fixed when it was closed (for
-- everyone on the sheet then). Dropped when the period is reopened, so the figures are live again.
CREATE TABLE period_person_carried (
    period_id  BIGINT         NOT NULL REFERENCES period (id),
    person_id  BIGINT         NOT NULL,
    carried    DECIMAL(15, 2) NOT NULL,
    PRIMARY KEY (period_id, person_id)
);

-- The period's history keeps each person's fixed carried figure as "<person id>=<carried>" too.
ALTER TABLE period_log ADD COLUMN person_carried VARCHAR(10000) DEFAULT '' NOT NULL;

-- A person's plans: an amount (two decimals), a start date, every N days (N >= 1) and an end date (not before the
-- start), listed in the order they were added. Generating makes a DRAFT claim for each plan date (the start, then
-- every N days) up to the end and the sheet's today that has none yet.
CREATE TABLE plan (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    amount DECIMAL(14, 2) NOT NULL,
    start_date DATE NOT NULL,
    every_days INT NOT NULL,
    end_date DATE NOT NULL
);
CREATE INDEX plan_sheet ON plan (sheet_id, id);
-- The plan dates a plan has made its claim for, each at most once.
CREATE TABLE plan_made (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    plan_id BIGINT NOT NULL REFERENCES plan (id),
    plan_date DATE NOT NULL,
    claim_id BIGINT NOT NULL,
    CONSTRAINT plan_made_unique UNIQUE (plan_id, plan_date)
);

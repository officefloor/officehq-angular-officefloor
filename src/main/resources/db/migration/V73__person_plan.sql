-- A person's plans: an amount, a start date, every N days (at least 1) and an end date, in the order they were
-- added (id). made_dates holds the plan dates (yyyy-mm-dd, comma separated, in order made) a claim was generated
-- for; a date listed there is not generated again.
CREATE TABLE person_plan (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id   VARCHAR(200)   NOT NULL REFERENCES sheet (id),
    person_id  BIGINT         NOT NULL REFERENCES person (id),
    amount     DECIMAL(16, 2) NOT NULL,
    start_date DATE           NOT NULL,
    every_days INT            NOT NULL,
    end_date   DATE           NOT NULL,
    made_dates VARCHAR(1000000) NOT NULL DEFAULT ''
);
CREATE INDEX person_plan_sheet ON person_plan (sheet_id);
CREATE TABLE ASOF.person_plan (
    id         BIGINT           NOT NULL,
    sheet_id   VARCHAR(400)     NOT NULL,
    person_id  BIGINT           NOT NULL,
    amount     DECIMAL(16, 2)   NOT NULL,
    start_date DATE             NOT NULL,
    every_days INT              NOT NULL,
    end_date   DATE             NOT NULL,
    made_dates VARCHAR(1000000) NOT NULL
);
CREATE INDEX "ASOF_PERSON_PLAN_SHEET" ON ASOF.person_plan (sheet_id);

-- A plan's amount changes: changed_on is the sheet's today when the amount was changed, amount_cents the new amount.
-- plan.amount_cents holds the amount now in force, used by every claim generated from then on; claims already
-- generated keep the amount they were made with. Listed oldest first (by id).
CREATE TABLE plan_change (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id      BIGINT NOT NULL REFERENCES plan (id),
    changed_on   DATE   NOT NULL,
    amount_cents BIGINT NOT NULL
);
CREATE INDEX plan_change_plan ON plan_change (plan_id, id);

-- Opening balances pasted onto a sheet: each pasted line adds its amount (in cents, 0 or more) to a
-- person's carried figure for a period. Several lines for the same person and period add up.
CREATE TABLE opening_balance (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  period_id  BIGINT       NOT NULL REFERENCES period (id),
  person_id  BIGINT       NOT NULL REFERENCES person (id),
  cents      BIGINT       NOT NULL,
  added_by   VARCHAR(200) NOT NULL,
  added_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT opening_balance_cents CHECK (cents >= 0)
);

-- Delegations of the steward role: a steward (delegator) lets a user act as a steward while the sheet's
-- today is from from_date to to_date, both inclusive. The oldest delegation in force wins.
CREATE TABLE sheet_delegation (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name  VARCHAR(100) NOT NULL,
    from_date  DATE         NOT NULL,
    to_date    DATE         NOT NULL,
    delegator  VARCHAR(100) NOT NULL,
    CHECK (from_date <= to_date)
);
CREATE INDEX sheet_delegation_user ON sheet_delegation (sheet_id, user_name);

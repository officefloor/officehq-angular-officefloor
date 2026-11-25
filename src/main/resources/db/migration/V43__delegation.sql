-- A steward delegates the steward role to a user name for a from-date to a to-date, inclusive, by the sheet's today.
-- While the sheet's today is inside the range the user acts as a steward (for the delegating steward, who must
-- still be a steward). The id keeps the order delegations were made.
CREATE TABLE sheet_delegation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name VARCHAR(200) NOT NULL,
    user_key VARCHAR(200) GENERATED ALWAYS AS (LOWER(user_name)),
    delegator VARCHAR(200) NOT NULL,
    delegator_key VARCHAR(200) GENERATED ALWAYS AS (LOWER(delegator)),
    from_date DATE NOT NULL,
    to_date DATE NOT NULL
);
CREATE INDEX sheet_delegation_user ON sheet_delegation (sheet_id, user_key, id);

-- Delegations of the steward role: a steward (steward_name) lets a user (user_name) act as a steward while the
-- sheet's today is from from_date to to_date, inclusive. Listed in the order they were made (id).
CREATE TABLE sheet_delegation (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id     VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name    VARCHAR(200) NOT NULL,
    steward_name VARCHAR(200) NOT NULL,
    from_date    DATE         NOT NULL,
    to_date      DATE         NOT NULL
);
CREATE INDEX sheet_delegation_sheet ON sheet_delegation (sheet_id);

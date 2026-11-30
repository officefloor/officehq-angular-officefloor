-- A person's approver: a user who may approve or reject the person's PENDING claims as a steward may
-- (unless they opened or last edited the claim). A new approver replaces the last; blank clears it.
CREATE TABLE person_approver (
    sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id  BIGINT       NOT NULL REFERENCES person (id),
    user_name  VARCHAR(200) NOT NULL,
    set_by     VARCHAR(200) NOT NULL,
    set_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (sheet_id, person_id)
);

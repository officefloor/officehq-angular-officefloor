-- Each user's choice of people-list columns on a sheet: the columns switched off on their screen
-- (a space-separated list; every column shown unless chosen). Not a change to the sheet's data:
-- it writes no audit line.
CREATE TABLE user_columns (
    sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    user_name VARCHAR(200)  NOT NULL,
    hidden    VARCHAR(1000) NOT NULL,
    PRIMARY KEY (sheet_id, user_name)
);

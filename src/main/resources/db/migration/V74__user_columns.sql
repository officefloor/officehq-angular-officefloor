-- The people-list columns each user has switched off on a sheet, kept per sheet and per user. No row: every column shown.
CREATE TABLE user_columns (
    sheet_id   VARCHAR(200)   NOT NULL,
    user_name  VARCHAR(200)   NOT NULL,
    hidden     VARCHAR(1000)  NOT NULL,
    CONSTRAINT user_columns_pk PRIMARY KEY (sheet_id, user_name)
);

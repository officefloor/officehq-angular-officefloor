-- The locale each user sees a sheet's figures in (en or de), kept per sheet and per user. No row: en.
CREATE TABLE user_locale (
    sheet_id   VARCHAR(200)  NOT NULL,
    user_name  VARCHAR(200)  NOT NULL,
    locale     VARCHAR(10)   NOT NULL,
    CONSTRAINT user_locale_pk PRIMARY KEY (sheet_id, user_name)
);

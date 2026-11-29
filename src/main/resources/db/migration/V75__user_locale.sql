-- Each user's locale on a sheet: how the screen shows figures to that user (en unless chosen).
-- Not a change to the sheet's data: it writes no audit line.
CREATE TABLE user_locale (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    user_name VARCHAR(200) NOT NULL,
    locale    VARCHAR(10)  NOT NULL,
    PRIMARY KEY (sheet_id, user_name)
);

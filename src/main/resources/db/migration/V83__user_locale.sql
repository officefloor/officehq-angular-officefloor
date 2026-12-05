-- Each user's locale (by signed-in name, across every sheet): how the screen writes figures for them.
-- A user with no row is en.
CREATE TABLE user_locale (
    user_name VARCHAR(200) PRIMARY KEY,
    locale    VARCHAR(10)  NOT NULL
);

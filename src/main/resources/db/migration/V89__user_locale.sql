-- Each user's locale (en or de), kept per user name ignoring case; a user without a row is en.
CREATE TABLE user_locale (
    user_key VARCHAR(200) PRIMARY KEY,
    locale VARCHAR(10) NOT NULL
);

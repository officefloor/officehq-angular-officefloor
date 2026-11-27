-- Each user's locale, by user name. Kept per user, not per sheet, so it has no ASOF mirror.
CREATE TABLE user_locale (user_name VARCHAR(200) PRIMARY KEY, locale VARCHAR(10) NOT NULL);

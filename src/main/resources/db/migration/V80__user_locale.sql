-- Each user's locale (en or de), kept per user name across every sheet. A user with no row is en.
-- Only how figures are shown on that user's screen depends on it; nothing is audited.
CREATE TABLE user_pref (
    user_name VARCHAR(255) PRIMARY KEY,
    locale VARCHAR(8) NOT NULL
);

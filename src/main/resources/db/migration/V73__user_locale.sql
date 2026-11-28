-- Each user's locale ('en' or 'de'): how figures are shown on that user's screen. Kept per user
-- (not per sheet); a user without a row is 'en'.
CREATE TABLE user_locale (
    user_name VARCHAR(200) PRIMARY KEY,
    locale    VARCHAR(10) NOT NULL,
    CONSTRAINT user_locale_known CHECK (locale IN ('en', 'de'))
);

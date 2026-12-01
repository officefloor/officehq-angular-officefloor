-- Each user's locale: how the screen shows them figures (en: 1234.56, de: 1.234,56). Kept per user across
-- every sheet; a user with no row has en.
CREATE TABLE user_locale (
    user_name VARCHAR(255) PRIMARY KEY,
    locale VARCHAR(8) NOT NULL
);

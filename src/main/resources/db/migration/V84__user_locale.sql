-- Each user's display locale (how figures are shown on their screen), kept per user across sheets.
-- No row: the default, en.
CREATE TABLE user_locale (
  user_name VARCHAR(200) PRIMARY KEY,
  locale VARCHAR(8) NOT NULL
);

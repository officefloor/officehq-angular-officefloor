-- Each user's display locale (en or de), kept per user name across sheets. A user with no row uses en.
CREATE TABLE user_locale (
    user_name VARCHAR(200) PRIMARY KEY,
    locale VARCHAR(8) NOT NULL
);

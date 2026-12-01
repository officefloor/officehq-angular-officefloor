-- Each user's choice of people-list columns: the columns they switched off, comma-separated. Kept per user
-- across every sheet; a user with no row sees every column.
CREATE TABLE user_columns (
    user_name VARCHAR(255) PRIMARY KEY,
    hidden VARCHAR(1024) NOT NULL
);

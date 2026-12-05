-- Each user's choice of people-list columns (by signed-in name, across every sheet): the columns switched off,
-- comma separated. A user with no row sees every column.
CREATE TABLE user_columns (
    user_name VARCHAR(200)  PRIMARY KEY,
    hidden    VARCHAR(1000) NOT NULL
);

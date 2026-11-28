-- Who watches a person, per signed-in user: one row per watching user, in the order they started
-- watching (id). Unwatching deletes the row; watching again starts a new one at the end.
CREATE TABLE person_watch (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    person_id BIGINT       NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    user_name VARCHAR(200) NOT NULL
);
CREATE UNIQUE INDEX person_watch_user ON person_watch (sheet_id, person_id, user_name);

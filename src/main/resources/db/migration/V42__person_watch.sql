-- A user may watch a person of a sheet (one row per user and person, ignoring the name's case). The id keeps the
-- order users started watching: a watched person's settled, approved or re-settled claim notifies each watcher in
-- that order.
CREATE TABLE person_watch (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    user_name VARCHAR(200) NOT NULL,
    user_key VARCHAR(200) GENERATED ALWAYS AS (LOWER(user_name)),
    CONSTRAINT person_watch_user UNIQUE (sheet_id, person_id, user_key)
);
CREATE INDEX person_watch_sheet ON person_watch (sheet_id, person_id, id);

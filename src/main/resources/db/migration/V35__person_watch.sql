-- Users watching a person, per user. The id keeps the order they started watching (a re-watch starts again).
CREATE TABLE person_watch (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  person_id BIGINT       NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  user_name VARCHAR(200) NOT NULL,
  UNIQUE (person_id, user_name)
);

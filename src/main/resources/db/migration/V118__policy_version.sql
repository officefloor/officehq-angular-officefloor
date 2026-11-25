-- The policy settings (rounding, floor, cap, terms, late-pct, clerk-limit) are versioned together:
-- every change to one of them is a new policy version, numbered from 1 per sheet in the order made.
-- from_date is the date the change is in force from (NULL: none, which counts on every date).
CREATE TABLE policy_version (
  sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
  version     INT          NOT NULL,
  setting_key VARCHAR(40)  NOT NULL,
  from_date   DATE         NULL,
  set_by      VARCHAR(200) NOT NULL,
  set_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (sheet_id, version)
);

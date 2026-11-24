-- The sheet's void reasons, in the order added. A reason is on a sheet's list at most once.
CREATE TABLE sheet_void_reason (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
  reason    VARCHAR(200) NOT NULL,
  added_by  VARCHAR(200) NOT NULL,
  UNIQUE (sheet_id, reason)
);
-- The reason a claim was voided with, chosen from its sheet's list; NULL when none was given.
ALTER TABLE claim ADD COLUMN void_reason VARCHAR(200);

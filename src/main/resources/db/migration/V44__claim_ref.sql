-- A claim may carry an external reference, unique on its sheet without regard to case. Null: none.
ALTER TABLE claim ADD COLUMN ext_ref VARCHAR(250);

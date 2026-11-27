-- A person's tags: lower-cased, trimmed, without repeats, sorted and comma separated (NULL = none).
ALTER TABLE person ADD COLUMN tags VARCHAR(2000);
ALTER TABLE ASOF.person ADD COLUMN tags VARCHAR(2000);

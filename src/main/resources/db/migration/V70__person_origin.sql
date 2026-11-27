-- The sheet a person was transferred from (null = they were not transferred in).
ALTER TABLE person ADD COLUMN origin VARCHAR(200);
ALTER TABLE ASOF.person ADD COLUMN origin VARCHAR(200);

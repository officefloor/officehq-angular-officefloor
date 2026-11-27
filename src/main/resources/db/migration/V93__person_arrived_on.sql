-- The sheet's today when a transfer brought the person to this sheet (null = they were not transferred in).
ALTER TABLE person ADD COLUMN arrived_on DATE;
ALTER TABLE ASOF.person ADD COLUMN arrived_on DATE;

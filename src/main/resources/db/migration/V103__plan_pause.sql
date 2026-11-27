-- A plan can be paused and resumed. paused_on holds the day it was paused while it is paused (NULL = running);
-- pauses holds the finished pauses as from..to (paused day..resumed day), comma separated. A plan date on or after
-- a pause's day and before its resume day is skipped.
ALTER TABLE person_plan ADD COLUMN paused_on DATE;
ALTER TABLE person_plan ADD COLUMN pauses VARCHAR(1000000) DEFAULT '' NOT NULL;
ALTER TABLE ASOF.person_plan ADD COLUMN paused_on DATE;
ALTER TABLE ASOF.person_plan ADD COLUMN pauses VARCHAR(1000000) DEFAULT '' NOT NULL;

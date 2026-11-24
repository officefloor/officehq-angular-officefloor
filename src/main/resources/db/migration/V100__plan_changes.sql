-- A plan's amount may be changed. changes holds its amount changes, oldest first, as
-- <changed-on>=<amount> (yyyy-MM-dd and two decimals), comma separated.
ALTER TABLE sheet_plan ADD COLUMN changes VARCHAR(1000000) NOT NULL DEFAULT '';

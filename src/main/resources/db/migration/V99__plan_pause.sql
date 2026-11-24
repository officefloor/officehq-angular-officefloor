-- A plan may be paused and resumed. paused is whether it is paused now; pauses holds its pause
-- intervals as <paused-on>:<resumed-on> (yyyy-MM-dd, resumed-on blank while still paused), comma
-- separated. A plan date on or after a paused-on and before its resumed-on is skipped.
ALTER TABLE sheet_plan ADD COLUMN paused BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE sheet_plan ADD COLUMN pauses VARCHAR(1000000) NOT NULL DEFAULT '';

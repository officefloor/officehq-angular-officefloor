-- Every change to a sheet's stored rows, in the order made (seq), stamped with the sheet's today when
-- it was made (made_on). One line per row written: the table, the row before (null for an insert) and
-- after (null for a delete), each its column values in table order, serialized. Written by a trigger
-- on every table that carries a sheet_id (installed on boot, see history.ChangeHistory). Replaying the
-- lines made while the sheet's today was on or before a date rebuilds the sheet as it stood at the end
-- of that date (a statement taken as of a date reads it).
CREATE TABLE change_log (
    seq        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id   VARCHAR(200) NOT NULL,
    table_name VARCHAR(200) NOT NULL,
    made_on    DATE,
    old_row    VARBINARY(1000000),
    new_row    VARBINARY(1000000)
);
CREATE INDEX change_log_sheet ON change_log (sheet_id, seq);

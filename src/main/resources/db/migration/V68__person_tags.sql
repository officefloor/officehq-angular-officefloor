-- A person may carry tags: trimmed, lower-cased, repeats dropped, kept sorted and comma separated (null for none).
-- A tag a person carries is kept among the sheet's tags (sheet_tag) as a claim's is.
ALTER TABLE person ADD COLUMN tags VARCHAR(2000);
ALTER TABLE person_merged ADD COLUMN tags VARCHAR(2000);
ALTER TABLE person_edit_log ADD COLUMN tags VARCHAR(2000);

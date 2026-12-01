-- A person's tags: trimmed, lower-cased, repeats dropped, sorted and comma separated ("a,b"); null when none.
ALTER TABLE person ADD COLUMN tags VARCHAR(2000);

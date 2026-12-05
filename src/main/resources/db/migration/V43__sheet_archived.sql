-- An archived sheet keeps everything visible but refuses every change. Only a steward archives it.
ALTER TABLE sheet ADD COLUMN archived BOOLEAN DEFAULT FALSE NOT NULL;

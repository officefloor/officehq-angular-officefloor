-- The version of a person: bumped on every edit. An editor saves only when the person is still at the
-- version it loaded, so a save never silently overwrites someone else's edit made in the meantime.
ALTER TABLE person ADD COLUMN version INT NOT NULL DEFAULT 0;

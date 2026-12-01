-- The sheet's today on which a person arrived by transfer (null: never transferred, or merged in). A later
-- transfer replaces it. A transfer can be undone only on this day.
ALTER TABLE person ADD COLUMN arrived_on DATE;

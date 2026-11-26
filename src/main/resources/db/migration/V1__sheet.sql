-- A sheet is the unit everything else is kept under. A sheet row exists once its id was loaded.
CREATE TABLE sheet (
    id         VARCHAR(200) PRIMARY KEY,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

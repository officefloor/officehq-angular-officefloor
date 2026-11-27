-- A sheet: everything else in the app is kept per sheet. A row is created the first time its id
-- is loaded; a sheet that was never loaded starts empty.
CREATE TABLE sheet (
    id         VARCHAR(200) PRIMARY KEY,
    created_by VARCHAR(200) NOT NULL
);

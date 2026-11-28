-- A sheet's added grades (beyond the built-in A, B and C), in the order they were added.
CREATE TABLE grade (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    grade    VARCHAR(10)  NOT NULL,
    CONSTRAINT grade_unique UNIQUE (sheet_id, grade)
);

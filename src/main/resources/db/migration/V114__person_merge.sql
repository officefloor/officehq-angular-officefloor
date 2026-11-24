-- A merged person is kept, hidden (merged_into names the person they were merged into), so the merge
-- can be undone; while hidden their name_key is freed for the sheet.
ALTER TABLE person ADD COLUMN merged_into BIGINT;

-- Each merge of a person into another: who made it and on which sheet-today, the claims that moved,
-- the merged person's own aliases (one per line) and the names added to the other's aliases (one per
-- line). undone once the merge is undone.
CREATE TABLE person_merge (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL,
    from_id BIGINT NOT NULL REFERENCES person(id),
    into_id BIGINT NOT NULL REFERENCES person(id),
    made_by VARCHAR(200) NOT NULL,
    made_on DATE NOT NULL,
    claim_ids VARCHAR(10000) NOT NULL,
    own_aliases VARCHAR(10000) NOT NULL,
    added_aliases VARCHAR(10000) NOT NULL,
    undone BOOLEAN DEFAULT FALSE NOT NULL
);
CREATE INDEX person_merge_into ON person_merge(sheet_id, into_id);

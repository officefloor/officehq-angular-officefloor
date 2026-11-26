-- Each merge of a person into another on a sheet, so the last merge into a person can be undone by the steward who
-- made it on the sheet-today it was made. saved holds the merged person's own rows (person, grades, terms,
-- retirements, snapshots, holds, watchers) as they were before the merge; claims the ids of the claims that moved;
-- aliases the aliases that moved (saved and aliases serialized, as Base64); name_aliased whether their name joined
-- the other's aliases.
CREATE TABLE person_merge (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    from_id BIGINT NOT NULL,
    into_id BIGINT NOT NULL,
    merged_by VARCHAR(200) NOT NULL,
    merged_on DATE NOT NULL,
    from_name VARCHAR(200) NOT NULL,
    name_aliased BOOLEAN NOT NULL,
    claims VARCHAR(100000) NOT NULL,
    aliases VARCHAR(1000000) NOT NULL,
    saved VARCHAR(1000000) NOT NULL,
    undone BOOLEAN DEFAULT FALSE NOT NULL
);
CREATE INDEX person_merge_into ON person_merge (sheet_id, into_id, id);

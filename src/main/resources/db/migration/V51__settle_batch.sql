-- Settle batches: a bulk settle that settles at least one claim (one going to PENDING counts) is a
-- batch, numbered 1, 2, ... per sheet in the order they happen. Each claim it settled keeps the batch
-- number (null: not settled by a batch; cleared when the claim is settled one at a time or rejected
-- back to OPEN).
CREATE TABLE settle_batch (
    sheet_id VARCHAR(200) NOT NULL,
    number   INT NOT NULL,
    by_user  VARCHAR(200) NOT NULL,
    PRIMARY KEY (sheet_id, number)
);
ALTER TABLE claim ADD COLUMN batch INT;

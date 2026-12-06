-- The value a policy version set its setting to, as shown (e.g. 2.00, 14, half-up; "" for none).
ALTER TABLE policy_version ADD COLUMN value_text VARCHAR(40) NOT NULL DEFAULT '';

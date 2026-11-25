-- The value a policy version set its setting to, as shown (e.g. 2.00, 5, half-up; blank for none).
ALTER TABLE policy_version ADD COLUMN setting_value VARCHAR(200) NOT NULL DEFAULT '';

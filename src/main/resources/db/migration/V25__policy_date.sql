-- A sheet's policy date (null: the sheet's today). A claim dated before it rounds half up; one dated
-- on or after it rounds half to even. A correction rounds by the date of the claim it corrects,
-- kept in corrects_date when the correction is added or edited.
ALTER TABLE sheet ADD COLUMN policy_date DATE;
ALTER TABLE claim ADD COLUMN corrects_date DATE;

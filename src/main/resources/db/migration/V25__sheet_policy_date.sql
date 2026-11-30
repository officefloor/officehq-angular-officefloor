-- The rounding policy date: a claim dated before it rounds its live figures (the rate step and the late
-- charge) half up; a claim dated on or after it rounds half to even. Null: the sheet's today. A correction
-- rounds by the date of the claim it corrects.
ALTER TABLE sheet ADD COLUMN policy_date DATE;

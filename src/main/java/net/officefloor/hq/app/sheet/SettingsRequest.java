package net.officefloor.hq.app.sheet;

/**
 * The body of saving a sheet's settings: the clerk limit (two decimals; blank = no limit) and the floor (two
 * decimals) and the terms (whole days) and the late percent (two decimals) and the policy date (yyyy-mm-dd;
 * blank = the sheet's today) and the period numbering from-date (yyyy-mm-dd; blank = off). A setting left out (null) is not changed.
 * gradeTerms holds the terms (whole days; blank = none, the grade uses the sheet's terms) to set per grade.
 * cap is the cap on a person's due-total (two decimals; blank = no cap).
 * proofThreshold is the due above which a claim needs a proof to be settled or approved (two decimals; blank =
 * none).
 * from holds, by setting key (clerk-limit, floor, terms, terms-A/B/C, late-pct, cap), the from-date (yyyy-mm-dd) a
 * dated setting's value is recorded from; a key absent or blank is recorded from the sheet's today.
 * noteThreshold is the due above which a claim cannot be opened with an empty note (two decimals; blank = none;
 * dated).
 * entryDate is the entry date (yyyy-mm-dd; blank = off; not dated): the default date of a new claim.
 * gradeGrace holds the grace days (whole days; blank = none) to set per grade; dated like the floor (from key
 * grace-A/B/C).
 * gradeProofThreshold holds the proof threshold (two decimals; blank = none, the grade uses the sheet's) to set per
 * grade; dated like the floor (from key proof-threshold-A/B/C).
 * graceDays is the grace days (whole days; blank = off; not dated).
 * permissions holds, by action (open, settle, void, reassign, close, reopen), the roles (comma separated; blank =
 * the standing rule) that may take it; an action left out is not changed. Not dated.
 * parent is the parent sheet's id (blank = none; not dated): its rates stand in for a grade with no rate.
 * fiscalStartMonth is the fiscal year start month (1 to 12; not dated).
 * alertThreshold is the alert threshold (two decimals; blank = off; not dated).
 * rounding is the rounding mode (half-up or half-even; blank = none; dated like the floor, from key rounding): a
 * claim whose date has one in force rounds its live figures by it, else by the policy date.
 * reviewThreshold is the due above which a claim goes to REVIEW when opened (two decimals; blank = none; dated
 * like the floor, from key review-threshold).
 * escalateAfter is the escalation gap (whole days; blank = off; not dated).
 * reviewSla is the review SLA (whole days; blank = none; not dated).
 * pendingSla is the pending SLA (whole days; blank = none; not dated).
 * proofKinds is the proof kinds (a comma separated list of receipt, photo; blank = none; not dated).
 * defaultGrade is the default grade (A, B or C; blank = A; not dated): the grade a quick-added person and an
 * import line with a blank grade get.
 * gradeClerkLimit holds the clerk limit (two decimals; blank = none, the grade uses the sheet's) to set per grade;
 * dated like the floor (from key clerk-limit-A/B/C).
 * scoreMid and scoreHigh are the score thresholds (whole numbers; blank = off; not dated).
 * scoreLog is the score log switch (on or blank; not dated).
 * maxOpen is the maximum of OPEN or PENDING claims per person (whole number; blank = none; not dated).
 * pot is the pot split across each balanced pool's members (two decimals; blank = none; not dated).
 */
public record SettingsRequest(String clerkLimit, String floor, String terms, String latePct, String policyDate,
        String periodNumberingFrom, java.util.Map<String, String> gradeTerms, String cap,
        java.util.Map<String, String> from, String proofThreshold, java.util.Map<String, String> permissions,
        String graceDays, String noteThreshold, String entryDate, java.util.Map<String, String> gradeGrace,
        java.util.Map<String, String> gradeProofThreshold, String pot, String parent,
        String fiscalStartMonth, String alertThreshold, String rounding, String reviewThreshold, String escalateAfter,
        String reviewSla, String proofKinds, String defaultGrade, java.util.Map<String, String> gradeClerkLimit,
        String scoreMid, String scoreHigh, String scoreLog, String maxOpen, String pendingSla) {
}

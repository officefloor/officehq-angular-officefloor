package net.officefloor.hq.app.settings;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of saving the settings: the signed-in user and each setting being changed. A setting left out
 * (null) is left as it is. The clerk limit has two decimals, blank for no limit; the floor has two
 * decimals; the terms are whole days; the policy date is yyyy-mm-dd, blank for the sheet's today; the period numbering from-date is
 * yyyy-mm-dd, blank for off. From gives, by setting key (floor, late-pct, terms, terms-A/B/C, clerk-limit, cap),
 * the date (yyyy-mm-dd) a dated setting's value is recorded from; blank or left out: the sheet's today.
 * The proof threshold has two decimals, blank for none; so has the note threshold.
 * Permissions gives, by action (open, settle, void, reassign, close, reopen, today), the roles that may take it,
 * comma separated (clerk, steward); blank for the standing rule.
 * The grace days are whole days, blank for off.
 * The escalation gap (escalate-after) is whole days, blank for off; it is not dated.
 * The entry date is yyyy-mm-dd, blank for off: while set, it is the default date of a new claim.
 * The terms per grade are whole days by grade (A, B or C), blank for the sheet's terms.
 * The grace per grade (grace-A/B/C, dated) is whole days by grade, blank for none.
 * The proof threshold per grade (proof-threshold-A/B/C, dated) has two decimals, by grade, blank for none (the sheet's).
 * The clerk limit per grade (clerk-limit-A/B/C, dated) has two decimals, by grade, blank for none (the sheet's).
 * The pot has two decimals, blank for none; it is not dated.
 * The alert threshold has two decimals, blank for off; it is not dated.
 * The parent is the id of a loaded sheet whose rates a grade with none in force falls back to, blank for none; it is not dated.
 * The fiscal start month is a whole month from 1 to 12; it is not dated.
 * The review threshold (review-threshold, dated) has two decimals, blank for none: a claim whose due is above
 * the one in force on its date goes to REVIEW when opened.
 * The review SLA (review-sla) is whole days, blank for none; it is not dated.
 * The score log (score-log) is on, or blank for off; it is not dated.
 * The score thresholds (score-mid, score-high) are whole numbers, blank for unset; they are not dated.
 * The proof kinds (proof-kinds) are a comma separated list of kinds (receipt, photo), blank for none; not dated.
 * The default grade (default-grade) is one of the grades (A, B, C), blank for A; it is not dated.
 * The maximum of open claims per person (max-open) is a whole number, blank for none; it is not dated.
 * The pending SLA (pending-sla) is whole days, blank for none; it is not dated.
 * The rounding mode (rounding, dated) is half-up or half-even, blank for none (the policy date decides).
 */
public record SettingsRequest(@NotBlank String user, String clerkLimit, String floor, String terms, String latePct, String policyDate, String periodNumberingFrom, java.util.Map<String, String> gradeTerms, String cap, String proofThreshold,
        String noteThreshold,
        java.util.Map<String, String> from, java.util.Map<String, String> permissions, String graceDays, String entryDate,
        java.util.Map<String, String> gradeGrace, java.util.Map<String, String> gradeProofThreshold, String pot,
        String alertThreshold,
        String parent, String fiscalStartMonth, String rounding, String reviewThreshold, String escalateAfter,
        String reviewSla, String proofKinds, String defaultGrade, java.util.Map<String, String> gradeClerkLimit,
        String scoreMid, String scoreHigh, String scoreLog, String maxOpen, String pendingSla) {
}

package net.officefloor.hq.app.setting;

/**
 * A validated change of the sheet's settings: the clerk limit with two decimals ("" for no limit)
 * the floor with two decimals, the terms in whole days, the late percent and the policy date
 * (yyyy-mm-dd, "" for blank); the period numbering from-date (yyyy-mm-dd, "" for off); the grade terms changed, by grade ("" for the sheet's terms); the cap with two decimals ("" for no cap); the proof threshold with two decimals ("" for none); each is null when it is not changed;
 * the roles permitted each action changed, by action (normalized, "" for the standing rule);
 * the grace days in whole days ("" for off; null when not changed); the note threshold with two decimals ("" for none; null when not changed);
 * the grade grace days changed, by grade ("" for none; empty when none changed);
 * the grade proof thresholds changed, by grade (two decimals, "" for none: the sheet's threshold; empty when none changed);
 * the entry date (yyyy-mm-dd, "" for off; null when not changed);
 * the pot with two decimals ("" for none; null when not changed);
 * the parent sheet id ("" for none; null when not changed);
 * the fiscal year start month (1 to 12; null when not changed);
 * the alert threshold with two decimals ("" for off; null when not changed);
 * the proof kinds, normalized and comma separated ("" for none; null when not changed);
 * the default grade (one of the grades, "" for blank: A; null when not changed);
 * the grade clerk limits changed, by grade (two decimals, "" for none: the sheet's limit; empty when none changed);
 * the score thresholds, mid and high, as whole numbers ("" for none; null when not changed);
 * the score log switch ("on", "" for off; null when not changed);
 * the from-date given for each dated setting, by key (one not given is from the sheet's today).
 */
public record SettingsChange(String sheetId, String user, String clerkLimit, String floor, String terms, String latePct, String policyDate, String periodNumberingFrom,
        java.util.Map<String, String> gradeTerms, String cap,
        java.util.Map<String, java.time.LocalDate> from, String proofThreshold,
        java.util.Map<String, String> perms, String graceDays, String noteThreshold, String entryDate,
        java.util.Map<String, String> gradeGrace, java.util.Map<String, String> gradeProof, String pot, String parent, String fiscalStartMonth, String alertThreshold, String rounding, String reviewThreshold, String escalateAfter, String reviewSla, String proofKinds, String defaultGrade,
        java.util.Map<String, String> gradeClerk, String scoreMid, String scoreHigh, String scoreLog, String maxOpen, String pendingSla) {
}

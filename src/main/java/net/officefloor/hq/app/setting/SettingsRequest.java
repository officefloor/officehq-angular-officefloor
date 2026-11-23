package net.officefloor.hq.app.setting;

/**
 * Request body to change the sheet's settings: who is acting, the clerk limit (blank: no limit), the
 * floor, the terms (whole days), the late percent and the policy date (yyyy-mm-dd; blank: the sheet's today). The period numbering from-date (yyyy-mm-dd; blank: off). A grade's own terms (by grade; blank: the sheet's terms). The cap (blank: no cap). The proof threshold (blank: none). A setting left out (null) is not changed.
 * The roles permitted each action (perm-<action>), by action, as a comma separated list (blank: the standing rule).
 * The grace days (whole days; blank: off). A grade's own grace days (by grade; blank: none). The note threshold (blank: none).
 * A grade's own proof threshold (by grade; blank: none, the sheet's threshold applies).
 * The entry date (yyyy-mm-dd; blank: off, a new claim takes the sheet's today).
 * The pot (two decimals; blank: none).
 * The parent sheet (a sheet id; blank: none).
 * The fiscal year start month (1 to 12).
 * The alert threshold (two decimals; blank: off).
 * The escalation gap (whole days; blank: off; undated).
 * The review SLA (whole days a REVIEW claim may wait from its review day; blank: none; undated).
 * The proof kinds (receipt or photo, comma separated; blank: none; undated).
 * The default grade of a new person (one of the grades; blank: A; undated).
 * A grade's own clerk limit (by grade; blank: none, the sheet's limit applies).
 * The score thresholds, mid and high (whole numbers; blank: none; undated).
 * The score log switch (on, or blank for off; undated).
 * The most OPEN or PENDING claims a person may have (a whole number; blank: none; undated).
 * The from-date of each dated setting saved, by key (yyyy-mm-dd; blank or left out: the sheet's today).
 */
public record SettingsRequest(String user, String clerkLimit, String floor, String terms, String latePct, String policyDate, String periodNumberingFrom,
        java.util.Map<String, String> gradeTerms, String cap, java.util.Map<String, String> from, String proofThreshold,
        java.util.Map<String, String> perms, String graceDays, String noteThreshold, String entryDate,
        java.util.Map<String, String> gradeGrace, java.util.Map<String, String> gradeProof, String pot, String parent, String fiscalStartMonth, String alertThreshold, String rounding, String reviewThreshold, String escalateAfter, String reviewSla, String proofKinds, String defaultGrade,
        java.util.Map<String, String> gradeClerk, String scoreMid, String scoreHigh, String scoreLog, String maxOpen, String pendingSla) {
}

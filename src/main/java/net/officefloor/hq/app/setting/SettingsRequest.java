package net.officefloor.hq.app.setting;

import java.util.List;

/**
 * Body of a save of the sheet's settings: the signed-in user, the clerk limit (blank for none), the
 * floor (blank for the default 1.00), and the terms (blank for the default 14 days),, the late percent (blank for the default 0.00), the policy date (blank for the sheet's today), and the keys the save changes (clerk-limit, floor, terms, late-pct; when absent,
 * the clerk limit only); and each grade's own terms, by grade (blank for the sheet's terms), saved for
 * the keys terms-<grade> the save changes; and, by dated key, the from-date (yyyy-mm-dd) its value is
 * recorded from (blank for the sheet's today); and, by key perm-<action>, the roles that may do it
 * (comma separated; blank for the standing rule); and each grade's grace days, by grade (blank for none),
 * saved for the keys grace-<grade> the save changes.
 */
public record SettingsRequest(String user, String clerkLimit, String floor, String terms, List<String> keys, String latePct,
        String policyDate, String periodNumberingFrom, java.util.Map<String, String> gradeTerms, String cap,
        java.util.Map<String, String> froms, String proofThreshold,
        java.util.Map<String, String> perms, String graceDays, String noteThreshold, String entryDate,
        java.util.Map<String, String> gradeGrace, java.util.Map<String, String> gradeProof, java.util.Map<String, String> gradeClerkLimit, String pot, String parent,
        String fiscalStartMonth, String alertThreshold, String rounding, String reviewThreshold,
        String escalateAfter, String reviewSla, String proofKinds, String defaultGrade,
        String scoreMid, String scoreHigh, String scoreLog, String maxOpen, String pendingSla) {
}

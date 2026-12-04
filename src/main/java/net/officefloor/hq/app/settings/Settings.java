package net.officefloor.hq.app.settings;

import java.util.List;

/** A sheet's settings as the screen sees them: each user's role, and the clerk limit (two decimals; null: no limit) the floor (two decimals), the terms (whole days) and the late percent (two decimals) and the policy date (yyyy-mm-dd; null: the sheet's today) and the period numbering from-date (yyyy-mm-dd; null: off), and each grade's own terms (whole days; null: the sheet's terms), and the cap on a person's due-total (two decimals; null: none), and the proof threshold (two decimals; null: none) — each figure the one in force on the sheet's today — and, for each dated key, every value recorded from its from-date (oldest first), and the permission matrix: each action's roles as a comma separated list (blank: the standing rule), and the grace days (whole days; null: off), and every delegation of the steward role made on the sheet, and the note threshold in force on the sheet's today (two decimals; null: none), and the entry date (yyyy-mm-dd; null: off — a new claim defaults to the sheet's today), and each grade's grace days in force on the sheet's today (whole days; null: none), and each grade's own proof threshold in force on the sheet's today (two decimals; null: none — the sheet's applies), and the pot (two decimals; null: none; not dated), and the parent sheet id (null: none; not dated), and the fiscal year start month (1 to 12; 1 unless set; not dated), and the alert threshold (two decimals; null: off; not dated), and the rounding mode in force on the sheet's today (half-up or half-even; null: none), and the review threshold in force on the sheet's today (two decimals; null: none), and the escalation gap (whole days; null: off; not dated), and the review SLA (whole days; null: none; not dated), and the proof kinds (a comma separated list of receipt and photo; null: none; not dated), and the default grade (A, B or C; null: blank, which means A; not dated), and each grade's own clerk limit in force on the sheet's today (two decimals; null: none — the sheet's applies). */
public record Settings(List<Role> roles, String clerkLimit, String floor, String terms, String latePct,
        String policyDate, String periodNumberingFrom, String termsA, String termsB, String termsC, String cap, String proofThreshold,
        java.util.Map<String, List<SettingsStore.DatedValue>> dated,
        java.util.Map<String, String> permissions, String graceDays, List<Delegation> delegations,
        String noteThreshold, String entryDate, String graceA, String graceB, String graceC,
        String proofThresholdA, String proofThresholdB, String proofThresholdC, String pot, String parent,
        String fiscalStartMonth, String alertThreshold, String rounding, String reviewThreshold,
        String escalateAfter, String reviewSla, String proofKinds, String defaultGrade,
        String clerkLimitA, String clerkLimitB, String clerkLimitC) {
}

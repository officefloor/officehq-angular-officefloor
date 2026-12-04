package net.officefloor.hq.app.settings;

/** Body of saving the sheet's settings: each setting to change; a setting left out (null) is left as it is. The clerk limit (blank: no limit), the floor (two decimals), the terms (whole days), the late percent (two decimals), the policy date (blank: the sheet's today), the period numbering from-date (blank: off), each grade's own terms (whole days), the cap (blank: none), the proof threshold (blank: none). Each dated setting's from-date (blank: the sheet's today). Each permission entry to change, by action (open, settle, void, reassign, close, reopen): a comma separated list of roles (blank: the standing rule). The grace days (whole days; blank: off). The note threshold (blank: none) and its from-date. The entry date (yyyy-mm-dd; blank: off). Each grade's grace days (whole days; blank: none) and their from-dates. Each grade's own proof threshold (two decimals; blank: none) and their from-dates. The pot (two decimals; blank: none; not dated). The parent sheet id (blank: none; not dated). The fiscal year start month (1 to 12; not dated). The alert threshold (two decimals; blank: off; not dated). The rounding mode (half-up or half-even; blank: none) and its from-date. The review threshold (blank: none) and its from-date. The escalation gap (whole days; blank: off; not dated). The review SLA (whole days; blank: none; not dated). The proof kinds (a comma separated list of receipt and photo; blank: none; not dated). The default grade (A, B or C; blank: A; not dated). Each grade's own clerk limit (two decimals; blank: none) and their from-dates. The score thresholds, mid and high (whole numbers; blank: none; not dated). The score log switch (on; blank: off; not dated). The maximum of open claims per person (whole number; blank: none; not dated). The pending SLA (whole days; blank: none; not dated). */
public record SettingsRequest(String clerkLimit, String floor, String terms, String latePct, String policyDate, String periodNumberingFrom,
        String termsA, String termsB, String termsC, String cap,
        String clerkLimitFrom, String floorFrom, String termsFrom, String latePctFrom, String termsAFrom,
        String termsBFrom, String termsCFrom, String capFrom, String proofThreshold, String proofThresholdFrom,
        java.util.Map<String, String> permissions, String graceDays,
        String noteThreshold, String noteThresholdFrom, String entryDate,
        String graceA, String graceB, String graceC, String graceAFrom, String graceBFrom, String graceCFrom,
        String proofThresholdA, String proofThresholdB, String proofThresholdC,
        String proofThresholdAFrom, String proofThresholdBFrom, String proofThresholdCFrom, String pot, String parent,
        String fiscalStartMonth, String alertThreshold, String rounding, String roundingFrom,
        String reviewThreshold, String reviewThresholdFrom, String escalateAfter, String reviewSla, String proofKinds, String defaultGrade,
        String clerkLimitA, String clerkLimitB, String clerkLimitC,
        String clerkLimitAFrom, String clerkLimitBFrom, String clerkLimitCFrom, String scoreMid, String scoreHigh, String scoreLog, String maxOpen, String pendingSla) {
}

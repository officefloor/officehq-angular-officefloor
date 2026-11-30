package net.officefloor.hq.app.setting;

/**
 * A checked save of the settings: who saves, the sheet, whether the clerk limit is set and its value
 * (null for none), and whether the floor is set and its value (two decimals), and whether the terms
 * are set and their value (whole days), each grade's own terms set, by grade (blank for the sheet's terms), and whether the late percent is set and its value (two decimals), and whether the policy date is set and its value (yyyy-mm-dd, blank for the sheet's today), and the permission entries set, by key perm-<action>.
 */
public record ValidSettings(String by, String sheetId, boolean setClerkLimit, String clerkLimit, boolean setFloor,
        String floor, boolean setTerms, String terms,
        boolean setLatePct, String latePct, boolean setPolicyDate, String policyDate,
        boolean setPeriodNumberingFrom, String periodNumberingFrom,
        java.util.Map<String, String> gradeTerms, boolean setCap, String cap,
        java.util.Map<String, String> froms, boolean setProofThreshold, String proofThreshold,
        java.util.Map<String, String> perms, boolean setGraceDays, String graceDays,
        boolean setNoteThreshold, String noteThreshold,
        boolean setEntryDate, String entryDate,
        java.util.Map<String, String> gradeGrace, java.util.Map<String, String> gradeProof, java.util.Map<String, String> gradeClerkLimit,
        boolean setPot, String pot, boolean setParent, String parent,
        boolean setFiscalStartMonth, String fiscalStartMonth, boolean setAlertThreshold, String alertThreshold,
        boolean setRounding, String rounding, boolean setReviewThreshold, String reviewThreshold,
        boolean setEscalateAfter, String escalateAfter,
        boolean setReviewSla, String reviewSla, boolean setProofKinds, String proofKinds,
        boolean setDefaultGrade, String defaultGrade,
        boolean setScoreMid, String scoreMid, boolean setScoreHigh, String scoreHigh,
        boolean setScoreLog, String scoreLog, boolean setMaxOpen, String maxOpen,
        boolean setPendingSla, String pendingSla) {

    /** The from-date given for the key, or null when none was given (the sheet's today). */
    public String fromOf(String key) {
        return froms.get(key);
    }

    /** ' from=<date>' when a from-date was given for the key, else blank: the end of its audit line. */
    public String fromText(String key) {
        String from = froms.get(key);
        return from == null ? "" : " from=" + from;
    }
}

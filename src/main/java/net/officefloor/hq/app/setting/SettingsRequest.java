package net.officefloor.hq.app.setting;

/** Body of saving the sheet's settings: each setting given is saved, one left out (null) is kept.
 *  clerkLimit: up to two decimals, blank for no limit; floor: up to two decimals, blank for the
 *  default (1.00); terms: a whole number of days, 0 or more, blank for the default (14). latePct: a percent, up to two decimals, blank
 *  for the default (0.00). policyDate: yyyy-MM-dd, blank for none (the sheet's today). periodNumberingFrom: yyyy-MM-dd, blank for off. termsA/termsB/termsC: a grade's own terms, a whole number of days, 0 or more, blank for none (the
 *  sheet's terms). cap: up to two decimals, blank for no cap. A body giving none saves the clerk limit as no limit.
 *  Each dated setting (clerk limit, floor, terms, late percent, a grade's terms, cap) has its
 *  from-date (clerkLimitFrom ... capFrom): yyyy-MM-dd, blank or left out for the sheet's today.
 *  proofThreshold: up to two decimals, blank for none; dated by proofThresholdFrom like the rest.
 *  permOpen ... permReopen: the permission matrix, the roles (clerk, steward) that may take each
 *  action, comma separated; blank for the standing rule. Not dated. permToday: the roles that may
 *  change the sheet's today, likewise (blank: anyone but a viewer).
 *  graceDays: a whole number of days, 0 or more, blank for off. Not dated.
 *  noteThreshold: up to two decimals, blank for none; dated by noteThresholdFrom like the rest.
 *  entryDate: yyyy-MM-dd, blank for off: the default date of a new claim. Not dated.
 *  graceA/graceB/graceC: a grade's grace days, a whole number of days, 0 or more, blank for none;
 *  dated by graceAFrom ... graceCFrom like the rest.
 *  proofThresholdA/B/C: a grade's own proof threshold, up to two decimals, blank for none (the
 *  sheet's); dated by proofThresholdAFrom ... proofThresholdCFrom like the rest.
 *  clerkLimitA/B/C: a grade's own clerk limit, up to two decimals, blank for none (the sheet's);
 *  dated by clerkLimitAFrom ... clerkLimitCFrom like the rest.
 *  pot: up to two decimals, blank for none. Not dated.
 *  alertThreshold: up to two decimals, blank for off. Not dated.
 *  escalateAfter: a whole number of days, 0 or more, blank for off. Not dated.
 *  proofKinds: the proof kinds (receipt, photo), comma separated, blank for none. Not dated.
 *  defaultGrade: one of the grades (A, B, C), blank for A. Not dated.
 *  reviewSla: a whole number of days, 0 or more, blank for none. Not dated.
 *  pendingSla: a whole number of days, 0 or more, blank for none. Not dated.
 *  fiscalStartMonth: a whole month, 1 to 12; anything else (blank too) is refused. Not dated.
 *  parent: the id of a sheet already loaded, blank for none; its rates stand in where this sheet has none. Not dated.
*  reviewThreshold: up to two decimals, blank for none; dated by reviewThresholdFrom like the rest.
 *  scoreMid/scoreHigh: the score thresholds, whole numbers (may be negative), blank for none. Not dated.
 *  scoreLog: the score log switch, on or blank (off). Not dated.
 *  maxOpen: the most OPEN or PENDING claims a person may have, a whole number, 0 or more, blank for none. Not dated.
 *  rounding: half-up or half-even, blank for none (rounding by the policy date); dated by roundingFrom like the rest. */
public record SettingsRequest(String clerkLimit, String floor, String terms, String latePct, String policyDate,
        String periodNumberingFrom, String termsA, String termsB, String termsC, String cap,
        String clerkLimitFrom, String floorFrom, String termsFrom, String latePctFrom, String termsAFrom,
        String termsBFrom, String termsCFrom, String capFrom, String proofThreshold, String proofThresholdFrom,
        String permOpen, String permSettle, String permVoid, String permReassign, String permClose,
        String permReopen, String graceDays, String noteThreshold, String noteThresholdFrom,
        String entryDate, String graceA, String graceB, String graceC, String graceAFrom, String graceBFrom,
        String graceCFrom, String proofThresholdA, String proofThresholdB, String proofThresholdC,
        String proofThresholdAFrom, String proofThresholdBFrom, String proofThresholdCFrom, String pot, String parent, String fiscalStartMonth,
        String alertThreshold, String rounding, String roundingFrom,
        String reviewThreshold, String reviewThresholdFrom, String escalateAfter, String reviewSla,
        String proofKinds, String defaultGrade, String clerkLimitA, String clerkLimitB, String clerkLimitC,
        String clerkLimitAFrom, String clerkLimitBFrom, String clerkLimitCFrom,
        String scoreMid, String scoreHigh, String scoreLog, String maxOpen, String pendingSla, String permToday) {

    /** The permission matrix entries given, by action (an entry left out is absent). */
    public java.util.Map<String, String> perms() {
        java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
        if (permOpen != null) m.put("open", permOpen);
        if (permSettle != null) m.put("settle", permSettle);
        if (permVoid != null) m.put("void", permVoid);
        if (permReassign != null) m.put("reassign", permReassign);
        if (permClose != null) m.put("close", permClose);
        if (permReopen != null) m.put("reopen", permReopen);
        if (permToday != null) m.put("today", permToday);
        return m;
    }
}

package net.officefloor.hq.app.setting;

/** Body of saving the sheet's settings: each setting given is saved, one left out (null) is kept.
 *  clerkLimit: up to two decimals, blank for no limit; floor: up to two decimals, blank for the
 *  default (1.00); terms: a whole number of days, 0 or more, blank for the default (14). latePct: a percent, up to two decimals, blank
 *  for the default (0.00). policyDate: yyyy-MM-dd, blank for none (the sheet's today). periodNumberingFrom: yyyy-MM-dd, blank for off. termsA/termsB/termsC: a grade's own terms, a whole number of days, 0 or more, blank for none (the
 *  sheet's terms). cap: up to two decimals, blank for no cap. A body giving none saves the clerk limit as no limit.
 *  Each dated setting (clerk limit, floor, terms, late percent, a grade's terms, cap) has its
 *  from-date (clerkLimitFrom ... capFrom): yyyy-MM-dd, blank or left out for the sheet's today.
 *  proofThreshold: up to two decimals, blank for none; dated by proofThresholdFrom like the rest. */
public record SettingsRequest(String clerkLimit, String floor, String terms, String latePct, String policyDate,
        String periodNumberingFrom, String termsA, String termsB, String termsC, String cap,
        String clerkLimitFrom, String floorFrom, String termsFrom, String latePctFrom, String termsAFrom,
        String termsBFrom, String termsCFrom, String capFrom, String proofThreshold, String proofThresholdFrom) {
}

package net.officefloor.hq.app.setting;

/**
 * A validated change of the sheet's settings: the clerk limit with two decimals ("" for no limit)
 * the floor with two decimals, the terms in whole days, the late percent and the policy date
 * (yyyy-mm-dd, "" for blank); the period numbering from-date (yyyy-mm-dd, "" for off); the grade terms changed, by grade ("" for the sheet's terms); the cap with two decimals ("" for no cap); each is null when it is not changed.
 */
public record SettingsChange(String sheetId, String user, String clerkLimit, String floor, String terms, String latePct, String policyDate, String periodNumberingFrom,
        java.util.Map<String, String> gradeTerms, String cap) {
}

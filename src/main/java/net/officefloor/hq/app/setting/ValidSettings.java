package net.officefloor.hq.app.setting;

/**
 * A checked save of the settings: who saves, the sheet, whether the clerk limit is set and its value
 * (null for none), and whether the floor is set and its value (two decimals), and whether the terms
 * are set and their value (whole days), each grade's own terms set, by grade (blank for the sheet's terms), and whether the late percent is set and its value (two decimals), and whether the policy date is set and its value (yyyy-mm-dd, blank for the sheet's today).
 */
public record ValidSettings(String by, String sheetId, boolean setClerkLimit, String clerkLimit, boolean setFloor,
        String floor, boolean setTerms, String terms,
        boolean setLatePct, String latePct, boolean setPolicyDate, String policyDate,
        boolean setPeriodNumberingFrom, String periodNumberingFrom,
        java.util.Map<String, String> gradeTerms, boolean setCap, String cap) {
}

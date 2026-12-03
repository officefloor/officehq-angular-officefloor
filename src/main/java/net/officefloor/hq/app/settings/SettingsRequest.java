package net.officefloor.hq.app.settings;

/** Body of saving the sheet's settings: each setting to change; a setting left out (null) is left as it is. The clerk limit (blank: no limit), the floor (two decimals), the terms (whole days), the late percent (two decimals), the policy date (blank: the sheet's today), the period numbering from-date (blank: off), each grade's own terms (whole days), the cap (blank: none). */
public record SettingsRequest(String clerkLimit, String floor, String terms, String latePct, String policyDate, String periodNumberingFrom,
        String termsA, String termsB, String termsC, String cap) {
}

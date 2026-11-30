package net.officefloor.hq.app.settings;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of saving the settings: the signed-in user and each setting being changed. A setting left out
 * (null) is left as it is. The clerk limit has two decimals, blank for no limit; the floor has two
 * decimals; the terms are whole days; the policy date is yyyy-mm-dd, blank for the sheet's today; the period numbering from-date is
 * yyyy-mm-dd, blank for off. The terms per grade are whole days by grade (A, B or C), blank for the sheet's terms.
 */
public record SettingsRequest(@NotBlank String user, String clerkLimit, String floor, String terms, String latePct, String policyDate, String periodNumberingFrom, java.util.Map<String, String> gradeTerms, String cap) {
}

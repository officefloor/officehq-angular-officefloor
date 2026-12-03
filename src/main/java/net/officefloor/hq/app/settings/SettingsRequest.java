package net.officefloor.hq.app.settings;

/** Body of saving the sheet's settings: each setting to change; a setting left out (null) is left as it is. The clerk limit (blank: no limit), the floor (two decimals), the terms (whole days), the late percent (two decimals). */
public record SettingsRequest(String clerkLimit, String floor, String terms, String latePct) {
}

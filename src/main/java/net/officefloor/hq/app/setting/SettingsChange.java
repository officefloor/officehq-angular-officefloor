package net.officefloor.hq.app.setting;

/**
 * A validated change of the sheet's settings: the clerk limit with two decimals ("" for no limit)
 * the floor with two decimals and the terms in whole days; either is null when it is not changed.
 */
public record SettingsChange(String sheetId, String user, String clerkLimit, String floor, String terms, String latePct) {
}

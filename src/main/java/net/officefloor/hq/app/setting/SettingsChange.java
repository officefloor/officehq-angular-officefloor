package net.officefloor.hq.app.setting;

/** A validated change of the sheet's settings: the clerk limit with two decimals ("" for no limit). */
public record SettingsChange(String sheetId, String user, String clerkLimit) {
}

package net.officefloor.hq.app.setting;

/** A checked save of the settings: who saves, the sheet and the clerk limit (null for none). */
public record ValidSettings(String by, String sheetId, String clerkLimit) {
}

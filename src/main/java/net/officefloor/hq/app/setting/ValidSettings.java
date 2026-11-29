package net.officefloor.hq.app.setting;

/**
 * A checked save of the settings: who saves, the sheet, whether the clerk limit is set and its value
 * (null for none), and whether the floor is set and its value (two decimals), and whether the terms
 * are set and their value (whole days).
 */
public record ValidSettings(String by, String sheetId, boolean setClerkLimit, String clerkLimit, boolean setFloor,
        String floor, boolean setTerms, String terms) {
}

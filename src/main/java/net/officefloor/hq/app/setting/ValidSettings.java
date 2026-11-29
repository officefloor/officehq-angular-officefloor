package net.officefloor.hq.app.setting;

/**
 * A checked save of the settings: who saves, the sheet, whether the clerk limit is set and its value
 * (null for none), and whether the floor is set and its value (two decimals).
 */
public record ValidSettings(String by, String sheetId, boolean setClerkLimit, String clerkLimit, boolean setFloor,
        String floor) {
}

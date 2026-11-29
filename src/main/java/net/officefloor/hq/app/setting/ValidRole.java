package net.officefloor.hq.app.setting;

/** A checked set of a role: who sets it, the sheet, the user name and the role. */
public record ValidRole(String by, String sheetId, String user, String role) {
}

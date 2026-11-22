package net.officefloor.hq.app.setting;

/** A validated assignment of a role to a user name on a sheet. */
public record RoleChange(String sheetId, String user, String name, Role role) {
}

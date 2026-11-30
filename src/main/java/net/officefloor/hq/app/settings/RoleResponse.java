package net.officefloor.hq.app.settings;

/** A user name and the role assigned to it on a sheet (clerk, steward or viewer). */
public record RoleResponse(String user, String role) {
}

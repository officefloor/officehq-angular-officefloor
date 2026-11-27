package net.officefloor.hq.app.sheet;

/** The body of setting a user's role on a sheet: the user name and the role (clerk, steward, viewer or restricted). */
public record RoleRequest(String user, String role) {
}

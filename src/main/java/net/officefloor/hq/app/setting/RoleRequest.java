package net.officefloor.hq.app.setting;

/** The body of assigning a role: the user name and the role (clerk, steward or viewer). */
public record RoleRequest(String user, String role) {
}

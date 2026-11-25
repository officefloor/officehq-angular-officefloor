package net.officefloor.hq.app.sheet;

/** Body of assigning a role: the user name and the role (clerk, steward or viewer). */
public record RoleRequest(String user, String role) {
}

package net.officefloor.hq.app.sheet;

/** Body of assigning a role: the user name and the role (clerk or steward). */
public record RoleRequest(String user, String role) {
}

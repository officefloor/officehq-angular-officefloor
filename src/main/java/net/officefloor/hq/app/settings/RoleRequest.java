package net.officefloor.hq.app.settings;

/** The body of a role set: the user name given the role, the role, and who makes the change. */
public record RoleRequest(String name, String role, String user) {
}

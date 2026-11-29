package net.officefloor.hq.app.setting;

/** Body of a set of a user name's role: the signed-in user and the role (clerk or steward). */
public record RoleRequest(String user, String role) {
}

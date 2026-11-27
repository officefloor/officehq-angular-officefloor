package net.officefloor.hq.app.setting;

/** Who assigns a role, the user name it is for, and the role (clerk or steward). */
public record RoleRequest(String by, String user, String role) {
}

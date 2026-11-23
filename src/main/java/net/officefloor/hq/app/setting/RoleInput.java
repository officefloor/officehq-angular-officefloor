package net.officefloor.hq.app.setting;

/** A validated role assignment: the trimmed user name and the role (clerk or steward). */
public record RoleInput(String user, String role) {
}

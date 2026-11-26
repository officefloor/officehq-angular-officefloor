package net.officefloor.hq.app.sheet;

/** A validated role assignment: a non-blank user name (trimmed) and clerk, steward, viewer or restricted. */
public record ValidRole(String user, String role) {
}

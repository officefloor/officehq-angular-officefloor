package net.officefloor.hq.app.sheet;

/** A role set on a sheet for a user name (clerk, steward, viewer or restricted). Any name with none set is a clerk. */
public record RoleResponse(String user, String role) {
}

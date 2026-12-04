package net.officefloor.hq.app.settings;

/** A user name's role on a sheet: clerk, steward, viewer or restricted. */
public record Role(String user, String role) {
}

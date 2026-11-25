package net.officefloor.hq.app.sheet;

/** A role a sheet assigns to a user name, as sent to the screen: {@code role} is clerk, steward or viewer. */
public record Role(String user, String role) {
}

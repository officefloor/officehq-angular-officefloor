package net.officefloor.hq.app.settings;

/** A user name's role on a sheet: clerk or steward. */
public record Role(String user, String role) {
    public static final String CLERK = "clerk";
    public static final String STEWARD = "steward";
}

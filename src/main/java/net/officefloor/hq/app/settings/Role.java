package net.officefloor.hq.app.settings;

/** A user name's role on a sheet: clerk, steward or viewer. A viewer sees everything and changes nothing. */
public record Role(String user, String role) {
    public static final String CLERK = "clerk";
    public static final String STEWARD = "steward";
    public static final String VIEWER = "viewer";

    /** The refusal shown to a viewer for any change. */
    public static final String VIEWER_REFUSED = "A viewer cannot change anything on this sheet.";

    /** Whether the name may be given as a role. */
    public static boolean known(String role) {
        return CLERK.equals(role) || STEWARD.equals(role) || VIEWER.equals(role);
    }
}

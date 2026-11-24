package net.officefloor.hq.app.settings;

/** A user name's role on a sheet: clerk, steward or viewer. A viewer sees everything and changes nothing. */
public record Role(String user, String role) implements java.io.Serializable {
    public static final String CLERK = "clerk";
    public static final String STEWARD = "steward";
    public static final String VIEWER = "viewer";

    /** The refusal shown to a viewer for any change. */
    public static final String VIEWER_REFUSED = "A viewer cannot change anything on this sheet.";

    /** The refusal shown for any change on an archived sheet. */
    public static final String ARCHIVED_REFUSED = "This sheet is archived; nothing on it can change.";

    /** Whether the name may be given as a role. */
    public static boolean known(String role) {
        return CLERK.equals(role) || STEWARD.equals(role) || VIEWER.equals(role);
    }
}

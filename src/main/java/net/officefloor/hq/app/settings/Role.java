package net.officefloor.hq.app.settings;

/** A user name's role on a sheet: clerk, steward, viewer or restricted. A viewer sees everything and changes
 *  nothing. A restricted user sees on the people list only their own person and the people of the crews
 *  that person leads or belongs to; every other figure is over everyone on the sheet. */
public record Role(String user, String role) implements java.io.Serializable {
    public static final String CLERK = "clerk";
    public static final String STEWARD = "steward";
    public static final String VIEWER = "viewer";
    public static final String RESTRICTED = "restricted";

    /** The refusal shown to a viewer for any change. */
    public static final String VIEWER_REFUSED = "A viewer cannot change anything on this sheet.";

    /** The refusal shown for any change on an archived sheet. */
    public static final String ARCHIVED_REFUSED = "This sheet is archived; nothing on it can change.";

    /** Whether the name may be given as a role. */
    public static boolean known(String role) {
        return CLERK.equals(role) || STEWARD.equals(role) || VIEWER.equals(role) || RESTRICTED.equals(role);
    }
}

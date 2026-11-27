package net.officefloor.hq.app.sheet;

/**
 * The viewer role: a viewer sees the whole sheet but may change nothing. Every form and action a viewer takes is
 * refused with its error, writing nothing; a bulk action goes through with nothing done (every selected item
 * refused).
 */
public final class Viewers {

    /** The role name of a viewer. */
    public static final String VIEWER = "viewer";

    private Viewers() {
    }

    /** Whether the user is a viewer on the sheet. */
    static boolean is(String id, String user, SheetStore store) {
        return user != null && VIEWER.equals(store.role(id, user.trim()));
    }

    /** Refuse the change, writing nothing, when the user is a viewer on the sheet. */
    static void refuse(String id, String user, SheetStore store) throws InvalidSheetException {
        if (is(id, user, store)) {
            throw new InvalidSheetException("A viewer may not change the sheet.");
        }
    }
}

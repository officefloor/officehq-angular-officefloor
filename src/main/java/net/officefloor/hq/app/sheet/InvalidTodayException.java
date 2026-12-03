package net.officefloor.hq.app.sheet;

/** The date given for a sheet's today is not a real yyyy-mm-dd date, or the user may not change it. */
public class InvalidTodayException extends Exception {
    public InvalidTodayException(String value) {
        super("'" + value + "' is not a date (yyyy-mm-dd).");
    }

    private InvalidTodayException(String message, boolean whole) {
        super(message);
    }

    /** The user's role may not change the sheet's today, by the permission matrix. */
    public static InvalidTodayException notAllowed(String role) {
        return new InvalidTodayException("Your role (" + role + ") may not change the sheet's today.", true);
    }
}

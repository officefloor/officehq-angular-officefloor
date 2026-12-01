package net.officefloor.hq.app.columns;

/** The columns given are not ones a user may switch off. */
public class InvalidColumnsException extends Exception {
    public InvalidColumnsException(String value) {
        super("'" + value + "' is not a column of the people list.");
    }
}

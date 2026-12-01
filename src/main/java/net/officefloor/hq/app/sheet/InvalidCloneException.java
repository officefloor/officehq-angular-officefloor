package net.officefloor.hq.app.sheet;

/** A clone of the sheet that is refused: not a steward, no id given, or the other sheet is not empty. */
public class InvalidCloneException extends Exception {
    public InvalidCloneException(String message) {
        super(message);
    }
}

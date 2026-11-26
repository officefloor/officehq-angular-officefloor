package net.officefloor.hq.app.sheet;

/** The grade given is not a grade, or is already retired. */
public class InvalidGradeException extends Exception {
    public InvalidGradeException(String message) {
        super(message);
    }
}

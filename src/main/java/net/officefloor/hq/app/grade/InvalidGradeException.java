package net.officefloor.hq.app.grade;

/** A grade that cannot be retired: not a grade, or already retired. */
public class InvalidGradeException extends Exception {
    public InvalidGradeException(String message) {
        super(message);
    }
}

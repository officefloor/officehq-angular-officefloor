package net.officefloor.hq.app.grade;

/** A retirement of a grade is not allowed: its sheet, user or grade is missing or not allowed. */
public class InvalidGradeException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidGradeException(String message) {
        super(message);
    }
}

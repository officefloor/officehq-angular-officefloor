package net.officefloor.hq.app.grade;

/** A grade change refused: responds 400 with the message. Nothing is written. */
public class InvalidGradeException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidGradeException(String message) {
        super(message);
    }
}

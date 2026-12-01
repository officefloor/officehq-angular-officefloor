package net.officefloor.hq.app.crew;

/** A crew, or a crew member, refused: responds 400 with the message. Nothing is written. */
public class InvalidCrewException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidCrewException(String message) {
        super(message);
    }
}

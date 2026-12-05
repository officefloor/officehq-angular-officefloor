package net.officefloor.hq.app.crew;

/** A crew, or a crew member, that is refused: nothing is written. */
public class InvalidCrewException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidCrewException(String message) {
        super(message);
    }
}

package net.officefloor.hq.app.crew;

/** A crew change that is refused; nothing is written. */
public class InvalidCrewException extends Exception {
    public InvalidCrewException(String message) {
        super(message);
    }
}

package net.officefloor.hq.app.crew;

/** A crew, or a member added to one, is not acceptable. */
public class InvalidCrewException extends Exception {

    public InvalidCrewException(String message) {
        super(message);
    }
}

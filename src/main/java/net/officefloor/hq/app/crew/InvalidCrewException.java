package net.officefloor.hq.app.crew;

/** A crew or crew member, its sheet or the signed-in user are missing or not allowed. */
public class InvalidCrewException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidCrewException(String message) {
        super(message);
    }
}

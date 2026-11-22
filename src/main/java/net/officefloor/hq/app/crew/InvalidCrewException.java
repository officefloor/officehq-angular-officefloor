package net.officefloor.hq.app.crew;

/** A crew or crew member add that is refused (a blank or taken name, no lead, the lead or a member again). */
public class InvalidCrewException extends Exception {
    public InvalidCrewException(String message) {
        super(message);
    }
}

package net.officefloor.hq.app.sheet;

/** The crew, or the member added to it, is refused: a blank or taken name, no lead, or its lead or a person already in it. */
public class InvalidCrewException extends Exception {
    public InvalidCrewException(String message) {
        super(message);
    }
}

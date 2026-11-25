package net.officefloor.hq.app.sheet;

/** No person with the given id is kept on the sheet. */
public class PersonNotFoundException extends Exception {
    public PersonNotFoundException(String message) {
        super(message);
    }
}

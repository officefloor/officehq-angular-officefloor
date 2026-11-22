package net.officefloor.hq.app.person;

/** No person with this id on the sheet. */
public class PersonNotFoundException extends Exception {
    public PersonNotFoundException(String personId) {
        super("No person " + personId + " on this sheet");
    }
}

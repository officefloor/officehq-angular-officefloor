package net.officefloor.hq.app.person;

/** No such person on the sheet. */
public class PersonNotFoundException extends Exception {
    public PersonNotFoundException(String sheetId, String personId) {
        super("No person " + personId + " on sheet " + sheetId + ".");
    }
}

package net.officefloor.hq.app.person;

/** The rule that a person's name is unique on the sheet, ignoring case and surrounding spaces. */
final class PersonNames {
    static final String TAKEN = "That name is already in use on this sheet.";
    static final String CONTACT_TAKEN = "That contact is already in use on this sheet.";

    private PersonNames() {
    }
}

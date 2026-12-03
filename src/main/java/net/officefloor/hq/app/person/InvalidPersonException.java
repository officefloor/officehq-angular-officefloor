package net.officefloor.hq.app.person;

/** A person's name is empty or already used on the sheet, or their grade is not one of the sheet's grades. */
public class InvalidPersonException extends Exception {
    public InvalidPersonException(String message) {
        super(message);
    }

    /** The name is already used by another person on the sheet. */
    public static InvalidPersonException nameInUse() {
        return new InvalidPersonException("That name is already used on this sheet.");
    }

    /** The contact is already another person's on the sheet. */
    public static InvalidPersonException contactInUse() {
        return new InvalidPersonException("That contact is already another person's on this sheet.");
    }
}

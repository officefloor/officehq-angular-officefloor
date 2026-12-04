package net.officefloor.hq.app.person;

/** Refuses a name already used by another person on the sheet (ignoring case and surrounding spaces). */
final class DuplicatePersonNameCheck {
    private DuplicatePersonNameCheck() {
    }

    static void check(PersonRepository repository, String sheetId, String name, Long exceptId)
            throws InvalidPersonException {
        if (repository.nameInUse(sheetId, name, exceptId)) {
            throw new InvalidPersonException("The name \"" + name.trim() + "\" is already in use on this sheet.");
        }
    }
}

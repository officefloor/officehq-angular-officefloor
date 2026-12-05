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

    /**
     * Refuses a name another sheet of the sheet's tree (its ancestors and descendants) already uses as a name or
     * alias, ignoring case and surrounding spaces; {@code exceptId} (when given) is a person who does not count.
     */
    static void checkTree(PersonRepository repository, net.officefloor.hq.app.sheet.SheetRepository sheets,
            String sheetId, String name, Long exceptId) throws InvalidPersonException {
        if (repository.nameInSheets(sheets.tree(sheetId), name, exceptId)) {
            throw new InvalidPersonException("The name \"" + name.trim() + "\" is already in use in this sheet's tree.");
        }
    }

    /** Refuses a contact (when given) already used by another person on the sheet. */
    static void checkContact(PersonRepository repository, String sheetId, String contact, Long exceptId)
            throws InvalidPersonException {
        if (contact != null && repository.contactInUse(sheetId, contact, exceptId)) {
            throw new InvalidPersonException("The contact \"" + contact + "\" is already in use on this sheet.");
        }
    }
}

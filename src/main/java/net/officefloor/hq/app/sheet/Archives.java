package net.officefloor.hq.app.sheet;

/**
 * An archived sheet: everything on it stays visible but every change to it is refused with its usual error,
 * writing nothing; a bulk action goes through with nothing done (every selected item refused).
 */
public final class Archives {

    private Archives() {
    }

    /** Whether the sheet is archived. */
    static boolean is(String id, SheetStore store) {
        return store.archived(id);
    }

    /** Refuse the change, writing nothing, when the sheet is archived. */
    static void refuse(String id, SheetStore store) throws InvalidSheetException {
        if (is(id, store)) {
            throw new InvalidSheetException("This sheet is archived; it may not be changed.");
        }
    }
}

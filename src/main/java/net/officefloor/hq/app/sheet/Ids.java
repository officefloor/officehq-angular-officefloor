package net.officefloor.hq.app.sheet;

/** Parsing of row ids taken from the path. */
final class Ids {
    private Ids() {
    }

    /** The id, or -1 when it is not a number (no row has that id). */
    static long parse(String id) {
        try {
            return Long.parseLong(id == null ? "" : id.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}

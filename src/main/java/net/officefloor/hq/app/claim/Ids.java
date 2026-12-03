package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;

/** Parses a numeric id taken from the path. */
final class Ids {
    private Ids() {
    }

    static long parse(String raw, String missing) throws InvalidSheetRequestException {
        try {
            return Long.parseLong(raw == null ? "" : raw.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(missing);
        }
    }
}

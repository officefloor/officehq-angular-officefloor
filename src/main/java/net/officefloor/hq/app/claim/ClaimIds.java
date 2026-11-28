package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.InvalidSheetException;

/** A claim id from its path. */
final class ClaimIds {
    private ClaimIds() {
    }

    static long parse(String claimId) throws InvalidSheetException {
        try {
            return Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
    }
}

package net.officefloor.hq.app.claim;

/** The rule for a correction: it names, by number, a SETTLED claim of the same person. */
final class Corrections {
    private Corrections() {
    }

    /** Refuse a correction naming no SETTLED claim of the person; nothing to check when it corrects none. */
    static void refuse(ClaimRepository claims, String sheetId, long personId, Integer corrects)
            throws InvalidClaimException {
        if (corrects != null && !claims.settledOf(sheetId, personId, corrects)) {
            throw new InvalidClaimException("A correction must name a SETTLED claim of the same person; claim "
                    + corrects + " is not one.");
        }
    }
}
